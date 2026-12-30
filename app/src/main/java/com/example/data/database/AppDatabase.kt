package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        VocabularyEntity::class,
        UserStatsEntity::class,
        ConnectorEntity::class,
        PrepositionEntity::class,
        SentencePatternEntity::class,
        DailyActivityEntity::class,
        FolderEntity::class,
        NoteEntity::class,
        ThemaEntity::class,
        VocabThemaLinkEntity::class
    ],
    version = 15,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun vocabularyDao(): VocabularyDao
    abstract fun userStatsDao(): UserStatsDao
    abstract fun connectorDao(): ConnectorDao
    abstract fun prepositionDao(): PrepositionDao
    abstract fun sentencePatternDao(): SentencePatternDao
    abstract fun dailyActivityDao(): DailyActivityDao
    abstract fun folderDao(): FolderDao
    abstract fun noteDao(): NoteDao
    abstract fun themaDao(): ThemaDao
    abstract fun vocabThemaLinkDao(): VocabThemaLinkDao

    companion object {
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vocabulary ADD COLUMN pluralPattern TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vocabulary ADD COLUMN themaId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vocabulary ADD COLUMN themaName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vocabulary ADD COLUMN themaNumber INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `themas` (" +
                        "`themaId` TEXT NOT NULL, " +
                        "`cefrLevel` TEXT NOT NULL, " +
                        "`themaNumber` INTEGER NOT NULL, " +
                        "`themaName` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`isDeleted` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`themaId`)" +
                        ")"
                )
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `vocab_thema_links` (" +
                        "`vocabId` INTEGER NOT NULL, " +
                        "`themaId` TEXT NOT NULL, " +
                        "`cefrLevel` TEXT NOT NULL, " +
                        "`themaNumber` INTEGER NOT NULL, " +
                        "`themaName` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`vocabId`, `themaId`)" +
                        ")"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vocab_thema_links_vocabId` ON `vocab_thema_links` (`vocabId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vocab_thema_links_themaId` ON `vocab_thema_links` (`themaId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vocab_thema_links_cefrLevel_themaId` ON `vocab_thema_links` (`cefrLevel`, `themaId`)")
                db.execSQL(
                    "INSERT OR IGNORE INTO `vocab_thema_links` (`vocabId`, `themaId`, `cefrLevel`, `themaNumber`, `themaName`, `createdAt`) " +
                        "SELECT `id`, `themaId`, `cefrLevel`, `themaNumber`, `themaName`, 0 FROM `vocabulary` " +
                        "WHERE `themaId` != '' AND `isDeleted` = 0"
                )
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "deutschlingo_database"
                )
                    .addMigrations(MIGRATION_13_14, MIGRATION_14_15)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }

        @androidx.annotation.VisibleForTesting
        fun overrideInstanceForTesting(database: AppDatabase?) {
            synchronized(this) {
                INSTANCE = database
            }
        }
    }
}
