package ir.hamrahyar.app.data

import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupArchiveMultiResourceTransactionTest {
    @Test
    fun installsDatabaseDocumentsAndReminderAudioTogether() = withFixture { f ->
        BackupArchiveMultiResourceTransaction.replace(f.replacements, f.rollback)
        assertEquals("new database", f.database.readText())
        assertEquals("new document", File(f.documents, "new.pdf").readText())
        assertEquals("new audio", File(f.audio, "new.m4a").readText())
        assertFalse(f.rollback.exists())
        assertTrue(f.replacements.all { !it.staged.exists() })
    }

    @Test
    fun failureInstallingAudioRestoresAllThreeOriginalResources() = withFixture { f ->
        var moves = 0
        val failure = runCatching {
            BackupArchiveMultiResourceTransaction.replace(
                f.replacements, f.rollback,
                move = { source, destination ->
                    moves++
                    if (moves == 6) throw IOException("simulated audio install failure")
                    Files.move(source.toPath(), destination.toPath())
                }
            )
        }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals("old database", f.database.readText())
        assertEquals("old document", File(f.documents, "old.pdf").readText())
        assertEquals("old audio", File(f.audio, "old.m4a").readText())
        assertFalse(f.rollback.exists())
    }

    @Test
    fun postRenameFailureRestoresAllOriginalResources() = withFixture { f ->
        var moves = 0
        val failure = runCatching {
            BackupArchiveMultiResourceTransaction.replace(
                f.replacements, f.rollback,
                move = { source, destination ->
                    moves++
                    Files.move(source.toPath(), destination.toPath())
                    if (moves == 6) throw IOException("failure after audio rename")
                }
            )
        }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals("old database", f.database.readText())
        assertEquals("old document", File(f.documents, "old.pdf").readText())
        assertEquals("old audio", File(f.audio, "old.m4a").readText())
        assertFalse(f.rollback.exists())
    }

    @Test
    fun failedInstallRemovesNewResourceWhenNoOriginalExisted() = withFixture { f ->
        f.audio.deleteRecursively()
        var moves = 0
        val failure = runCatching {
            BackupArchiveMultiResourceTransaction.replace(
                f.replacements, f.rollback,
                move = { source, destination ->
                    moves++
                    if (moves == 5) throw IOException("audio stage failed")
                    Files.move(source.toPath(), destination.toPath())
                }
            )
        }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals("old database", f.database.readText())
        assertEquals("old document", File(f.documents, "old.pdf").readText())
        assertFalse(f.audio.exists())
        assertFalse(f.rollback.exists())
    }

    private data class Fixture(
        val root: File,
        val database: File,
        val documents: File,
        val audio: File,
        val replacements: List<BackupArchiveMultiResourceTransaction.Replacement>,
        val rollback: File
    )

    private fun withFixture(block: (Fixture) -> Unit) {
        val root = Files.createTempDirectory("hamrahyar-multi-restore").toFile()
        val dbDir = File(root, "db").apply { mkdirs() }
        val filesDir = File(root, "files").apply { mkdirs() }
        val database = File(dbDir, "hamrahyar.db").apply { writeText("old database") }
        val stagedDb = File(dbDir, "hamrahyar.db.staged").apply { writeText("new database") }
        val documents = File(filesDir, "document-attachments").apply {
            mkdirs(); File(this, "old.pdf").writeText("old document")
        }
        val stagedDocuments = File(filesDir, "document-attachments.staged").apply {
            mkdirs(); File(this, "new.pdf").writeText("new document")
        }
        val audio = File(filesDir, "reminder-audio").apply {
            mkdirs(); File(this, "old.m4a").writeText("old audio")
        }
        val stagedAudio = File(filesDir, "reminder-audio.staged").apply {
            mkdirs(); File(this, "new.m4a").writeText("new audio")
        }
        val fixture = Fixture(
            root, database, documents, audio,
            listOf(
                BackupArchiveMultiResourceTransaction.Replacement(stagedDb, database, "database.sqlite", false),
                BackupArchiveMultiResourceTransaction.Replacement(stagedDocuments, documents, "documents", true),
                BackupArchiveMultiResourceTransaction.Replacement(stagedAudio, audio, "reminder-audio", true)
            ),
            File(dbDir, "rollback")
        )
        try { block(fixture) } finally { root.deleteRecursively() }
    }
}
