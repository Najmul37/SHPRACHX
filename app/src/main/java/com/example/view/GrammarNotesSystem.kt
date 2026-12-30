package com.example.view

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.VocabularyEntity
import com.example.ui.theme.*

data class GrammarNoteResult(
    val structure: String,          // e.g., "warten auf + Akk"
    val preposition: String,        // e.g., "auf"
    val case: String,               // "Akk" or "Dat"
    val isReflexive: Boolean,       // true if reflexive
    val baseVerbOrWord: String,     // e.g. "warten"
    val localizedHint: String       // e.g. "wait for"
)

object GrammarNotesSystem {

    // Pre-mapped dictionary of common verbs for pixel-perfection
    private val prepMap = mapOf(
        "warten" to Pair("auf", "Akk"),
        "denken" to Pair("an", "Akk"),
        "glauben" to Pair("an", "Akk"),
        "hoffen" to Pair("auf", "Akk"),
        "entscheiden" to Pair("für", "Akk"),
        "freuen" to Pair("auf", "Akk"),
        "erinnern" to Pair("an", "Akk"),
        "interessieren" to Pair("für", "Akk"),
        "sprechen" to Pair("mit", "Dat"),
        "arbeiten" to Pair("an", "Dat"),
        "gehören" to Pair("zu", "Dat"),
        "fragen" to Pair("nach", "Dat"),
        "suchen" to Pair("nach", "Dat"),
        "bitten" to Pair("um", "Akk"),
        "danken" to Pair("für", "Akk"),
        "antworten" to Pair("auf", "Akk")
    )

    // Direct Dativ verbs (no preposition required)
    private val datVerbs = setOf(
        "helfen", "danken", "antworten", "gehören", "gefallen", 
        "schmecken", "passen", "gratulieren", "verzeihen", "folgen"
    )

    // Known prepositions to look up
    private val akkPreps = listOf("für", "um", "durch", "gegen", "ohne")
    private val datPreps = listOf("mit", "zu", "nach", "bei", "von", "aus", "seit", "gegenüber")
    private val wechselPreps = listOf("auf", "an", "in", "über", "unter", "vor", "hinter", "neben", "zwischen")

    /**
     * Extracts and builds a structured grammar note from any generic VocabularyEntity.
     * Ready for both present pre-mapped entries and future AI-generated fields.
     */
    fun getGrammarNote(vocab: VocabularyEntity): GrammarNoteResult? {
        val rawWord = vocab.word.trim()
        val pos = vocab.partOfSpeech.lowercase()

        // Grammar notes are highly relevant for verbs (or other parts of speech if they contain verb structures)
        if (pos != "verb" && !rawWord.lowercase().startsWith("sich ")) {
            return null
        }

        val wordLower = rawWord.lowercase()
        val isReflexive = wordLower.contains("sich") || 
                vocab.exampleSentence.lowercase().let { 
                    it.contains(" mich ") || it.contains(" dich ") || it.contains(" sich ") || it.contains(" uns ") || it.contains(" euch ")
                }

        // Clean base word removing "sich"
        val baseWord = if (wordLower.startsWith("sich ")) {
            rawWord.substring(5).trim()
        } else {
            rawWord
        }.trim()

        val baseWordLower = baseWord.lowercase()

        // 1. Initial Attempt: Dictionary Map
        val mapped = prepMap[baseWordLower]
        if (mapped != null) {
            val (prep, case) = mapped
            val reflexivePrefix = if (isReflexive) "sich " else ""
            val structure = "$reflexivePrefix$baseWord $prep + $case"
            return GrammarNoteResult(
                structure = structure,
                preposition = prep,
                case = case,
                isReflexive = isReflexive,
                baseVerbOrWord = baseWord,
                localizedHint = getHintFor(baseWordLower, prep, case)
            )
        }

        // 2. Second Attempt: Check direct Dativ verb
        if (datVerbs.contains(baseWordLower)) {
            val reflexivePrefix = if (isReflexive) "sich " else ""
            val structure = "$reflexivePrefix$baseWord + Dat"
            return GrammarNoteResult(
                structure = structure,
                preposition = "",
                case = "Dat",
                isReflexive = isReflexive,
                baseVerbOrWord = baseWord,
                localizedHint = "requires dative object"
            )
        }

        // 3. Future Support / Dynamic Parser logic simulation:
        // Automatically identify preposition and case usage in the example sentence.
        val sentence = vocab.exampleSentence.lowercase()
        var detectedPrep = ""
        var detectedCase = ""

        // Check for preposition in the sentence
        val allPreps = akkPreps + datPreps + wechselPreps
        for (prep in allPreps) {
            if (sentence.contains(" $prep ")) {
                detectedPrep = prep
                break
            }
        }

        if (detectedPrep.isNotEmpty()) {
            // Check case based on preposition class or following pronouns/articles
            detectedCase = when {
                akkPreps.contains(detectedPrep) -> "Akk"
                datPreps.contains(detectedPrep) -> "Dat"
                else -> {
                    // Two-way preposition. Check case clues in example sentence:
                    if (sentence.contains(" den ") || sentence.contains(" einen ") || sentence.contains(" mich ") || sentence.contains(" dich ") || sentence.contains(" ihn ") || sentence.contains(" das ")) {
                        "Akk"
                    } else if (sentence.contains(" dem ") || sentence.contains(" einem ") || sentence.contains(" einer ") || sentence.contains(" mir ") || sentence.contains(" dir ") || sentence.contains(" der ")) {
                        "Dat"
                    } else {
                        "Akk" // Default fallback for direction
                    }
                }
            }
        } else {
            // Direct object detection based on pronoun clues
            if (sentence.contains(" mir ") || sentence.contains(" dir ") || sentence.contains(" ihm ") || sentence.contains(" der ") || sentence.contains(" dem ")) {
                detectedCase = "Dat"
            } else if (sentence.contains(" mich ") || sentence.contains(" dich ") || sentence.contains(" ihn ") || sentence.contains(" den ")) {
                detectedCase = "Akk"
            } else {
                detectedCase = "Akk" // Default transitive case representation
            }
        }

        val reflexivePrefix = if (isReflexive) "sich " else ""
        val structure = if (detectedPrep.isNotEmpty()) {
            "$reflexivePrefix$baseWord $detectedPrep + $detectedCase"
        } else {
            "$reflexivePrefix$baseWord + $detectedCase"
        }

        return GrammarNoteResult(
            structure = structure,
            preposition = detectedPrep,
            case = detectedCase,
            isReflexive = isReflexive,
            baseVerbOrWord = baseWord,
            localizedHint = getHintFor(baseWordLower, detectedPrep, detectedCase)
        )
    }

    private fun getHintFor(verb: String, prep: String, case: String): String {
        return when (verb) {
            "warten" -> "wait for"
            "denken" -> "think of"
            "glauben" -> "grieve/believe in"
            "hoffen" -> "hope for"
            "entscheiden" -> "decide on"
            "freuen" -> "look forward to / rejoice at"
            "erinnern" -> "remember"
            "interessieren" -> "be interested in"
            "sprechen" -> "speak with"
            "arbeiten" -> "work on"
            "gehören" -> "belong to"
            "fragen" -> "ask about"
            "suchen" -> "search for"
            "bitten" -> "request / ask for"
            "helfen" -> "help"
            "danken" -> "thank"
            else -> if (prep.isNotEmpty()) "use with $prep (+$case)" else "takes $case"
        }
    }
}

@Composable
fun GrammarNoteCard(
    vocab: VocabularyEntity,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val note = GrammarNotesSystem.getGrammarNote(vocab) ?: return

    val caseColor = if (note.case == "Akk") Color(0xFFFF4B4B) else Color(0xFF1CB0F6) // DuoRed or DuoBlue
    val caseBg = if (note.case == "Akk") Color(0xFFFF4B4B).copy(alpha = 0.08f) else Color(0xFF1CB0F6).copy(alpha = 0.08f)
    val caseBorder = if (note.case == "Akk") Color(0xFFFF4B4B).copy(alpha = 0.25f) else Color(0xFF1CB0F6).copy(alpha = 0.25f)
    val circleEmoji = if (note.case == "Akk") "🔴" else "🔵"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = if (isDark) DuoDarkCard else Color(0xFFF8FAFC),
                shape = RoundedCornerShape(12.dp)
            )
            .border(
                width = 1.dp,
                color = if (isDark) DuoDarkBorder else DuoLightGray,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Tag Reflexive Verb
        if (note.isReflexive) {
            Box(
                modifier = Modifier
                    .background(
                        color = Color(0xFF9C27B0).copy(alpha = 0.10f),
                        shape = RoundedCornerShape(6.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = Color(0xFF9C27B0).copy(alpha = 0.25f),
                        shape = RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Reflexive Verb",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF9C27B0)
                )
            }
        }

        // Section Title
        Text(
            text = "GRAMMAR NOTE",
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            color = DuoGray,
            letterSpacing = 1.sp
        )

        val parts = note.structure.split("+")
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 1.dp)
        ) {
            val leftSide = if (parts.size > 1) parts[0].trim() + " + " else note.structure
            Text(
                text = leftSide,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                color = if (isDark) Color.White else DuoSlate
            )
            
            if (parts.size > 1) {
                val rightSide = parts[1].trim() // "Akk" or "Dat"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(caseBg, RoundedCornerShape(6.dp))
                        .border(1.dp, caseBorder, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(text = circleEmoji, fontSize = 10.sp, modifier = Modifier.padding(end = 4.dp))
                    Text(
                        text = rightSide,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = caseColor
                    )
                }
            }
        }

        if (note.localizedHint.isNotEmpty()) {
            Text(
                text = "(${note.localizedHint})",
                fontSize = 11.sp,
                color = DuoGray,
                textAlign = TextAlign.Center
            )
        }
    }
}
