package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SavedDrawingEntity::class,
        NotebookFolderEntity::class,
        NotebookEntity::class,
        NotebookPageEntity::class,
        PdfDocumentEntity::class,
        HtmlDocumentEntity::class,
        StudySessionEntity::class,
        DocumentVersionEntity::class,
    ],
    version = 6,
    exportSchema = false
)
abstract class PanDrawDatabase : RoomDatabase() {
    abstract fun savedDrawingDao(): SavedDrawingDao
    abstract fun notebookDao(): NotebookDao
    abstract fun pdfDocumentDao(): PdfDocumentDao
    abstract fun htmlDocumentDao(): HtmlDocumentDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun documentVersionDao(): DocumentVersionDao

    companion object {
        @Volatile
        private var INSTANCE: PanDrawDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notebooks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `coverColorArgb` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notebook_pages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `notebookId` INTEGER NOT NULL,
                        `pageIndex` INTEGER NOT NULL,
                        `canvasStyleName` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`notebookId`) REFERENCES `notebooks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_notebook_pages_notebookId` ON `notebook_pages` (`notebookId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pdf_documents` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `pageCount` INTEGER NOT NULL,
                        `lastOpenedPage` INTEGER NOT NULL,
                        `annotationsMapJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `label` TEXT NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `completedAt` INTEGER NOT NULL,
                        `dayKey` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notebook_folders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorArgb` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `notebooks` ADD COLUMN `folderId` INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `document_versions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `docType` TEXT NOT NULL,
                        `docId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `extractedText` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_document_versions_docType_docId` ON `document_versions` (`docType`, `docId`)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `saved_drawings` ADD COLUMN `folderId` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `saved_drawings` ADD COLUMN `isFavorite` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `saved_drawings` ADD COLUMN `workspaceType` TEXT NOT NULL DEFAULT 'INFINITE_WHITEBOARD'")
                db.execSQL("ALTER TABLE `notebooks` ADD COLUMN `isFavorite` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `pdf_documents` ADD COLUMN `folderId` INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE `pdf_documents` ADD COLUMN `isFavorite` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `pdf_documents` ADD COLUMN `bookmarksJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `pdf_documents` ADD COLUMN `readingMode` TEXT NOT NULL DEFAULT 'CONTINUOUS'")
                db.execSQL("ALTER TABLE `pdf_documents` ADD COLUMN `readingTheme` TEXT NOT NULL DEFAULT 'DAY'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `html_documents` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `sourceUri` TEXT DEFAULT NULL,
                        `lastScrollY` INTEGER NOT NULL DEFAULT 0,
                        `scrollPercent` REAL NOT NULL DEFAULT 0,
                        `savedLocalStorageJson` TEXT NOT NULL DEFAULT '{}',
                        `savedDomStateJson` TEXT NOT NULL DEFAULT '{}',
                        `bookmarksJson` TEXT NOT NULL DEFAULT '[]',
                        `notesText` TEXT NOT NULL DEFAULT '',
                        `readerTheme` TEXT NOT NULL DEFAULT 'DAY',
                        `zoomPercent` INTEGER NOT NULL DEFAULT 100,
                        `interactionCount` INTEGER NOT NULL DEFAULT 0,
                        `folderId` INTEGER DEFAULT NULL,
                        `isFavorite` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        const val DB_NAME = "atelier_workspace.db"
        private const val LEGACY_DB_NAME = "pandraw_history.db"

        private fun migrateLegacyDatabaseIfNeeded(context: Context) {
            val newDbFile = context.getDatabasePath(DB_NAME)
            val legacyDbFile = context.getDatabasePath(LEGACY_DB_NAME)
            if (!newDbFile.exists() && legacyDbFile.exists()) {
                newDbFile.parentFile?.mkdirs()
                runCatching {
                    legacyDbFile.copyTo(newDbFile, overwrite = false)
                    listOf("-wal", "-shm").forEach { suffix ->
                        val legacySidecar = context.getDatabasePath("$LEGACY_DB_NAME$suffix")
                        val newSidecar = context.getDatabasePath("$DB_NAME$suffix")
                        if (legacySidecar.exists() && !newSidecar.exists()) {
                            legacySidecar.copyTo(newSidecar, overwrite = false)
                        }
                    }
                }
            }
        }

        fun getInstance(context: Context): PanDrawDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appContext = context.applicationContext
                    migrateLegacyDatabaseIfNeeded(appContext)
                    Room.databaseBuilder(
                        appContext,
                        PanDrawDatabase::class.java,
                        DB_NAME
                    )
                        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                        .build()
                        .also { INSTANCE = it }
                }
            }
        }
    }
}
