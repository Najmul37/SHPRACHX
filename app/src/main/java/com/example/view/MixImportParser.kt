package com.example.view

import com.example.data.database.VocabularyEntity
import com.example.data.database.normalizeForDuplicateCheck

data class MixInvalidRecord(
    val recordIndex: Int,
    val rawSnippet: String,
    val wordPreview: String,
    val reason: String
)

data class MixDuplicateRecord(
    val recordIndex: Int,
    val entity: VocabularyEntity,
    val reason: String,
    val isIntraBatchDuplicate: Boolean = false
)

data class MixValidationResult(
    val detectedThema: String = "",
    val effectiveThemaName: String = "",
    val selectedLevel: String = "A1",
    val totalRecords: Int = 0,
    val validRecords: List<VocabularyEntity> = emptyList(),
    val duplicates: List<MixDuplicateRecord> = emptyList(),
    val invalidRecords: List<MixInvalidRecord> = emptyList(),
    val typeCounts: Map<String, Int> = emptyMap()
) {
    val hasIssues: Boolean get() = duplicates.isNotEmpty() || invalidRecords.isNotEmpty()
    val isCompletelyValid: Boolean get() = validRecords.isNotEmpty() && !hasIssues
}

object MixImportParser {

    val SUPPORTED_LEVELS = listOf("A1", "A2", "B1", "B2", "C1")

    val SUPPORTED_TYPES = listOf(
        "Noun",
        "Verb",
        "Adjective",
        "Adverb",
        "Conjunction",
        "Preposition",
        "Conjunction / Preposition",
        "Other"
    )

    private val BOUNDARY_KEY_REGEX = Regex(
        pattern = """(?:^|[\s|;•])(WORD|ENGLISH|EN|BANGLA|BN|EXAMPLE|LEVEL|TYPE|PLURAL|PATTERN|PRÄTERITUM|PRÄT|PRAETERITUM|PRAET|PERFEKT|GRAMMAR|COMPARATIVE|SUPERLATIVE|TOPIC|THEMA)\s*:""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val VALID_RECORD_LEVELS = setOf("A1", "A2", "B1", "B2", "C1", "C2")

    private fun canonicalizeKey(rawKey: String): String {
        return when (rawKey.trim().uppercase()) {
            "ENGLISH" -> "EN"
            "BANGLA" -> "BN"
            "PRÄTERITUM", "PRÄT", "PRAETERITUM", "PRAET" -> "PRÄT"
            else -> rawKey.trim().uppercase()
        }
    }

    private fun cleanFieldValue(rawValue: String): String {
        var cleaned = rawValue.trim()
        // Strip trailing field separators used on single-line entries (e.g., "das Haus |" -> "das Haus")
        while (cleaned.endsWith("|") || cleaned.endsWith(";")) {
            cleaned = cleaned.dropLast(1).trim()
        }
        return cleaned
    }

    private data class ParsedChunk(
        val fields: Map<String, String>,
        val rawSnippet: String
    )

    /**
     * Extracts optional document-level Thema header (e.g., "Thema: Alltag & Familie")
     * appearing before the first vocabulary record, plus individual record field maps.
     */
    private fun extractHeaderAndChunks(rawText: String): Pair<String, List<ParsedChunk>> {
        val normalized = rawText.replace("\r\n", "\n").replace("\r", "\n")
        val lines = normalized.split("\n")

        var detectedThema = ""
        val bodyLines = mutableListOf<String>()
        var seenRecordContent = false

        for (line in lines) {
            val trimmed = line.trim()
            if (!seenRecordContent) {
                if (trimmed.isEmpty()) continue
                val matches = BOUNDARY_KEY_REGEX.findAll(trimmed).toList()
                if (matches.size == 1 && canonicalizeKey(matches[0].groupValues[1]) == "THEMA") {
                    val themaVal = cleanFieldValue(trimmed.substring(matches[0].range.last + 1))
                    if (themaVal.isNotEmpty() && detectedThema.isEmpty()) {
                        detectedThema = themaVal
                    }
                    continue
                }
                seenRecordContent = true
            }
            bodyLines.add(line)
        }

        val bodyText = bodyLines.joinToString("\n").trim()
        if (bodyText.isEmpty()) {
            return detectedThema to emptyList()
        }

        // Split on blank lines first to preserve malformed block boundaries cleanly
        val paragraphs = bodyText.split(Regex("""\n[ \t]*\n+"""))
        val chunks = mutableListOf<ParsedChunk>()

        for (para in paragraphs) {
            val trimmedPara = para.trim()
            if (trimmedPara.isEmpty()) continue

            val matches = BOUNDARY_KEY_REGEX.findAll(trimmedPara).toList()
            if (matches.isEmpty()) {
                chunks.add(ParsedChunk(emptyMap(), trimmedPara))
                continue
            }

            // Check if non-whitespace garbage precedes the very first recognized key in this paragraph
            val firstKeyStart = matches.first().groups[1]!!.range.first
            val leadingNoise = trimmedPara.substring(0, firstKeyStart).trim()
            if (leadingNoise.isNotEmpty()) {
                // Only treat leading noise as separate invalid snippet if it's not a pure separator
                val cleanedNoise = leadingNoise.trim('|', ';', '-', '•', ' ')
                if (cleanedNoise.isNotEmpty()) {
                    chunks.add(ParsedChunk(emptyMap(), cleanedNoise))
                }
            }

            var currentFields = linkedMapOf<String, String>()
            var recordStartIdx = matches.first().groups[1]!!.range.first

            for (i in matches.indices) {
                val match = matches[i]
                val keyGroup = match.groups[1]!!
                val key = canonicalizeKey(keyGroup.value)
                val valueStart = match.range.last + 1
                val valueEnd = if (i + 1 < matches.size) {
                    matches[i + 1].groups[1]!!.range.first
                } else {
                    trimmedPara.length
                }
                val value = cleanFieldValue(trimmedPara.substring(valueStart, valueEnd))

                val startsNewRecord =
                    (key == "WORD" && currentFields.containsKey("WORD")) ||
                        (key != "WORD" && currentFields.containsKey(key))

                if (startsNewRecord) {
                    val snippet = trimmedPara.substring(recordStartIdx, keyGroup.range.first).trim()
                    chunks.add(ParsedChunk(currentFields, snippet))
                    currentFields = linkedMapOf()
                    recordStartIdx = keyGroup.range.first
                }

                if (key == "THEMA" && detectedThema.isEmpty() && value.isNotEmpty()) {
                    detectedThema = value
                }

                // Preserve first occurrence if duplicate key triggered flush; otherwise record latest
                currentFields[key] = value
            }

            if (currentFields.isNotEmpty()) {
                val snippet = trimmedPara.substring(recordStartIdx).trim()
                chunks.add(ParsedChunk(currentFields, snippet))
            }
        }

        return detectedThema to chunks
    }

    /**
     * Classifies a parsed record into one of the canonical word types, or returns an error string
     * when explicit TYPE is unrecognized or inferred type is ambiguous.
     */
    fun classifyWordType(fields: Map<String, String>): Result<String> {
        val explicitRaw = fields["TYPE"]?.trim().orEmpty()
        if (explicitRaw.isNotEmpty()) {
            val normalized = explicitRaw.lowercase().replace("\\s+".toRegex(), " ")
            return when (normalized) {
                "noun", "nomen", "substantiv" -> Result.success("Noun")
                "verb", "verben" -> Result.success("Verb")
                "adjective", "adjektiv", "adj" -> Result.success("Adjective")
                "adverb", "adverbs" -> Result.success("Adverb")
                "conjunction", "conjunctions", "konjunktion" -> Result.success("Conjunction")
                "preposition", "prepositions", "präposition" -> Result.success("Preposition")
                "conjunction / preposition",
                "conjunction/preposition",
                "preposition / conjunction",
                "preposition/conjunction" -> Result.success("Conjunction / Preposition")
                "other", "others", "particle", "partikel", "expression", "phrase", "interjection", "pronoun" ->
                    Result.success("Other")
                else -> Result.failure(
                    IllegalArgumentException(
                        "Unrecognized TYPE '$explicitRaw'. Use Noun, Verb, Adjective, Adverb, Conjunction, Preposition, Conjunction / Preposition, or Other."
                    )
                )
            }
        }

        // Structural inference when TYPE is omitted
        val wordLower = fields["WORD"]?.trim()?.lowercase().orEmpty()
        val hasPluralOrPattern = !fields["PLURAL"].isNullOrBlank() || !fields["PATTERN"].isNullOrBlank()
        val hasArticlePrefix = wordLower.startsWith("der ") || wordLower.startsWith("die ") || wordLower.startsWith("das ")
        val hasVerbFields = !fields["PRÄT"].isNullOrBlank() ||
            !fields["PERFEKT"].isNullOrBlank() ||
            !fields["GRAMMAR"].isNullOrBlank()
        val hasAdjFields = !fields["COMPARATIVE"].isNullOrBlank() || !fields["SUPERLATIVE"].isNullOrBlank()

        val nounClue = hasPluralOrPattern || (hasArticlePrefix && !hasVerbFields && !hasAdjFields)
        val clueCount = listOf(nounClue, hasVerbFields, hasAdjFields).count { it }

        return when {
            clueCount > 1 -> Result.failure(
                IllegalArgumentException("Conflicting type fields detected (Noun/Verb/Adjective clues mixed); specify TYPE explicitly.")
            )
            nounClue -> Result.success("Noun")
            hasVerbFields -> Result.success("Verb")
            hasAdjFields -> Result.success("Adjective")
            else -> Result.failure(
                IllegalArgumentException("Missing or ambiguous word TYPE (add TYPE: or type-specific fields like PLURAL/PERFEKT/COMPARATIVE).")
            )
        }
    }

    fun parseAndValidate(
        rawText: String,
        selectedLevel: String,
        enteredThemaName: String,
        existingVocab: List<VocabularyEntity>
    ): MixValidationResult {
        val cleanLevel = selectedLevel.trim().uppercase().ifEmpty { "A1" }
        val (detectedThema, chunks) = extractHeaderAndChunks(rawText)
        val effectiveThema = enteredThemaName.trim().ifEmpty { detectedThema }

        val validRecords = mutableListOf<VocabularyEntity>()
        val duplicates = mutableListOf<MixDuplicateRecord>()
        val invalidRecords = mutableListOf<MixInvalidRecord>()
        val typeCounts = linkedMapOf<String, Int>()

        val existingByNorm = existingVocab
            .filter { !it.isDeleted }
            .associateBy { normalizeForDuplicateCheck(it.word) }
        val seenInBatch = mutableSetOf<String>()

        val levelCode = when (cleanLevel) {
            "A1" -> 1
            "A2" -> 2
            "B1" -> 3
            "B2" -> 4
            "C1" -> 5
            else -> 1
        }

        chunks.forEachIndexed { idx, chunk ->
            val recordNum = idx + 1
            val fields = chunk.fields
            val snippet = chunk.rawSnippet.take(140)

            if (fields.isEmpty()) {
                invalidRecords.add(
                    MixInvalidRecord(
                        recordIndex = recordNum,
                        rawSnippet = snippet,
                        wordPreview = snippet.take(30),
                        reason = "Unrecognized format — no valid keys (e.g. WORD:, EN:, BN:) found."
                    )
                )
                return@forEachIndexed
            }

            val word = fields["WORD"]?.trim().orEmpty()
            val preview = word.ifEmpty { fields.values.firstOrNull()?.take(30).orEmpty().ifEmpty { "Record #$recordNum" } }

            if (word.isEmpty()) {
                invalidRecords.add(
                    MixInvalidRecord(
                        recordIndex = recordNum,
                        rawSnippet = snippet,
                        wordPreview = preview,
                        reason = "Missing headword 'WORD:'."
                    )
                )
                return@forEachIndexed
            }

            val en = fields["EN"]?.trim().orEmpty()
            val bn = fields["BN"]?.trim().orEmpty()
            if (en.isEmpty() && bn.isEmpty()) {
                invalidRecords.add(
                    MixInvalidRecord(
                        recordIndex = recordNum,
                        rawSnippet = snippet,
                        wordPreview = word,
                        reason = "Missing meaning (provide EN: or BN:)."
                    )
                )
                return@forEachIndexed
            }

            val recordLevelRaw = fields["LEVEL"]?.trim()?.uppercase().orEmpty()
            if (recordLevelRaw.isNotEmpty() && recordLevelRaw !in VALID_RECORD_LEVELS) {
                invalidRecords.add(
                    MixInvalidRecord(
                        recordIndex = recordNum,
                        rawSnippet = snippet,
                        wordPreview = word,
                        reason = "Invalid CEFR LEVEL '$recordLevelRaw'."
                    )
                )
                return@forEachIndexed
            }

            val typeResult = classifyWordType(fields)
            val resolvedType = typeResult.getOrElse { err ->
                invalidRecords.add(
                    MixInvalidRecord(
                        recordIndex = recordNum,
                        rawSnippet = snippet,
                        wordPreview = word,
                        reason = err.message ?: "Unable to determine word type."
                    )
                )
                return@forEachIndexed
            }

            var exampleSentence = fields["EXAMPLE"]?.trim().orEmpty()
            var exampleTranslation = ""
            if (exampleSentence.contains("/")) {
                val parts = exampleSentence.split("/")
                exampleSentence = parts[0].trim()
                exampleTranslation = parts.subList(1, parts.size).joinToString("/").trim()
            }

            val lowerWord = word.lowercase()
            val article = if (resolvedType == "Noun") {
                when {
                    lowerWord.startsWith("der ") -> "der"
                    lowerWord.startsWith("die ") -> "die"
                    lowerWord.startsWith("das ") -> "das"
                    else -> ""
                }
            } else ""

            val pluralRaw = fields["PLURAL"]?.trim().orEmpty()
            val patternRaw = fields["PATTERN"]?.trim().orEmpty()
            val praetRaw = fields["PRÄT"]?.trim().orEmpty()
            val perfektRaw = fields["PERFEKT"]?.trim().orEmpty()
            val grammarRaw = fields["GRAMMAR"]?.trim().orEmpty()
            val comparativeRaw = fields["COMPARATIVE"]?.trim().orEmpty()
            val superlativeRaw = fields["SUPERLATIVE"]?.trim().orEmpty()

            val entity = VocabularyEntity(
                word = word,
                englishMeaning = en,
                banglaMeaning = bn,
                partOfSpeech = resolvedType,
                cefrLevel = cleanLevel,
                exampleSentence = exampleSentence,
                exampleTranslation = exampleTranslation,
                levelCode = levelCode,
                article = article,
                pluralForm = if (resolvedType == "Noun") pluralRaw else "",
                pluralPattern = if (resolvedType == "Noun") patternRaw else "",
                praeteritumForm = if (resolvedType == "Verb") praetRaw else "",
                perfektForm = if (resolvedType == "Verb") perfektRaw else "",
                grammarForm = if (resolvedType == "Verb") grammarRaw else "",
                comparativeForm = if (resolvedType == "Adjective") comparativeRaw else "",
                superlativeForm = if (resolvedType == "Adjective") superlativeRaw else "",
                topic = effectiveThema.ifEmpty {
                    fields["TOPIC"]?.trim().orEmpty().ifEmpty { "General" }
                },
                themaName = effectiveThema,
                isImported = true
            )

            val normWord = normalizeForDuplicateCheck(word)
            val existingMatch = existingByNorm[normWord]
            if (existingMatch != null) {
                duplicates.add(
                    MixDuplicateRecord(
                        recordIndex = recordNum,
                        entity = entity,
                        reason = "Already exists in vocabulary (${existingMatch.cefrLevel} • ${existingMatch.word})"
                    )
                )
                return@forEachIndexed
            }

            if (!seenInBatch.add(normWord)) {
                duplicates.add(
                    MixDuplicateRecord(
                        recordIndex = recordNum,
                        entity = entity,
                        reason = "Duplicate entry within this Mix Import block",
                        isIntraBatchDuplicate = true
                    )
                )
                return@forEachIndexed
            }

            validRecords.add(entity)
            typeCounts[resolvedType] = (typeCounts[resolvedType] ?: 0) + 1
        }

        return MixValidationResult(
            detectedThema = detectedThema,
            effectiveThemaName = effectiveThema,
            selectedLevel = cleanLevel,
            totalRecords = chunks.size,
            validRecords = validRecords,
            duplicates = duplicates,
            invalidRecords = invalidRecords,
            typeCounts = typeCounts
        )
    }

    fun getSampleMixTemplate(): String = """
Thema: Alltag & Einkaufen

WORD: der Korb
PLURAL: die Körbe
PATTERN: + umlaut + -e
EN: basket
BN: ঝুড়ি
TYPE: Noun
EXAMPLE: Der Korb ist voll mit Obst. / The basket is full of fruit.

WORD: das Wasser | PLURAL: No plural (usually uncountable) | EN: water | BN: পানি | TYPE: Noun | EXAMPLE: Ich trinke kaltes Wasser. / I drink cold water.

WORD: der Zucker
PLURAL: —
EN: sugar
BN: চিনি
TYPE: Noun
EXAMPLE: Der Kaffee ist ohne Zucker. / The coffee is without sugar.

WORD: kaufen
PRÄT: kaufte
PERFEKT: hat gekauft
EN: to buy
BN: কেনা
GRAMMAR: Akk
TYPE: Verb
EXAMPLE: Wir kaufen heute Brot. / We are buying bread today.

WORD: frisch
COMPARATIVE: frischer
SUPERLATIVE: am frischesten
EN: fresh
BN: তাজা
TYPE: Adjective
EXAMPLE: Das Brot ist sehr frisch. / The bread is very fresh.

WORD: oft
EN: often
BN: প্রায়ই
TYPE: Adverb
EXAMPLE: Ich gehe oft in den Supermarkt. / I often go to the supermarket.

WORD: weil
EN: because
BN: কারণ
TYPE: Conjunction
EXAMPLE: Ich koche heute, weil ich Zeit habe. / I am cooking today because I have time.

WORD: mit
EN: with
BN: সাথে
TYPE: Preposition
EXAMPLE: Ich bezahle mit Karte. / I pay by card.

WORD: während
EN: while / during
BN: যখন / চলাকালীন
TYPE: Conjunction / Preposition
EXAMPLE: Während des Einkaufs telefoniere ich nicht. / During shopping I do not talk on the phone.

WORD: Hallo
EN: hello
BN: হ্যালো
TYPE: Other
EXAMPLE: Hallo, was darf es sein? / Hello, what would you like?
""".trimIndent()
}
