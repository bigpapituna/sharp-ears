package com.bigpapituna.sharpears.data

import com.bigpapituna.sharpears.engine.family.ProfileFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 2.2.1 QA: every preference file the app opens per profile is in [ProgressFiles.NAMES], so backup, import and profile
 * deletion cover it; the files opened without a profile are the phone's own (the mic setup, the report token, the
 * roster). Read from the sources, so a new store that forgets to join the list fails here.
 */
class ProgressFilesCoverageTest {
    private val sources = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.toList()

    @Test fun everyPerProfileFileIsBackedUpAndDeletedWithItsProfile() {
        val perProfile = mutableSetOf<String>()
        for (f in sources) {
            val text = f.readText()
            Regex("""fileFor\("([a-z]+)"""").findAll(text).forEach { perProfile += it.groupValues[1] }
            // Stores that name their file in a constant: fileFor(FILE, ...) with const val FILE = "kid".
            if (Regex("""fileFor\((?:\w+\.)?FILE\b""").containsMatchIn(text) && !text.contains("PlayStore.FILE"))
                Regex("""const val FILE = "([a-z]+)"""").find(text)?.let { perProfile += it.groupValues[1] }
        }
        assertTrue("found the stores: $perProfile", perProfile.size >= 10)
        for (name in perProfile) assertTrue("\"$name\" is opened per profile but missing from ProgressFiles.NAMES", name in ProgressFiles.NAMES)
        // Every per-profile name is deleted with a profile; only the shared ones stay.
        for (name in ProgressFiles.NAMES - ProfileFiles.SHARED) assertTrue(name, "$name.p4" in ProfileFiles.filesOf("p4", ProgressFiles.NAMES))
    }

    @Test fun theFilesOpenedWithoutAProfileAreThePhones() {
        val phoneWide = sources.flatMap { f -> Regex("""getSharedPreferences\("([a-z]+)"""").findAll(f.readText()).map { it.groupValues[1] }.toList() }.toSet()
        assertEquals(setOf("mic", "reports"), phoneWide)
        assertTrue("the mic setup travels in a backup", "mic" in ProgressFiles.NAMES && "mic" in ProfileFiles.SHARED)
    }

    /**
     * The parent brief's event logs are files, not preferences: the folders the app keeps under its files folder are the
     * phone's (imported songs, run recordings, the voice model) or the per-profile logs, and the logs go into the backup,
     * come back from it and are deleted with their profile.
     */
    @Test fun thePerProfileLogsAreBackedUpRestoredAndDeletedWithTheirProfile() {
        val folders = sources.flatMap { f -> Regex("""File\(context\.filesDir, "([a-z-]+)"""").findAll(f.readText()).map { it.groupValues[1] }.toList() }.toSet()
        // 2.21: the plates' photos (named after their profile) and the media host's mirror (step photos, Trending) are the phone's.
        assertEquals(setOf("runs", "user", "kokoro", "songs-import", "cookbook", "media"), folders)
        assertEquals(listOf(EventLog.DIR), ProgressFiles.LOGS)
        fun source(name: String) = sources.first { it.name == name }.readText()
        val files = source("ProgressFiles.kt")
        assertTrue("export carries the logs", Regex("""Briefs\.exportLogs\(""").containsMatchIn(files) && files.contains("ProgressBackup.encode(files, events)"))
        assertTrue("import restores them", files.contains("Briefs.restoreLogs(context, backup.events"))
        assertTrue("deleting a profile deletes its log", Regex("""fun delete\(id: String\)[\s\S]*?Briefs\.forget\(app, id\)""").containsMatchIn(source("Profiles.kt")))
    }

    /**
     * My songs (2.8.1): the list is one phone-wide file (the phone's shelf, like the older imports in files/user), so the
     * progress export carries it and an import writes it back; it holds each song's bytes too, so a restored phone gets the
     * files under files/songs-import back (SongRepository.mine). Deleting a profile leaves it.
     */
    @Test fun mySongsAreSharedBackedUpAndCarryTheirFiles() {
        assertEquals("mysongs", SongRepository.MINE_FILE)
        assertTrue(SongRepository.MINE_FILE in ProgressFiles.NAMES && SongRepository.MINE_FILE in ProfileFiles.SHARED)
        assertTrue(SongRepository.MINE_FILE in ProfileFiles.backupFiles(ProgressFiles.NAMES, listOf("owner", "p2")))
        assertTrue(SongRepository.MINE_FILE !in ProfileFiles.filesOf("p2", ProgressFiles.NAMES))
        assertEquals("songs-import", SongRepository.MINE_DIR)
        val repo = sources.first { it.name == "SongRepository.kt" }.readText()
        assertTrue("the list keeps the bytes", repo.contains("putString(KEY_BYTES + id, java.util.Base64.getEncoder().encodeToString(bytes))"))
        assertTrue("the list is written before the file",
            Regex("""minePrefs\.edit\(commit = true\)[\s\S]{0,200}?File\(context\.filesDir, meta\.file\)\.writeBytes\(bytes\)""").containsMatchIn(repo))
        assertTrue("a missing file is written back", Regex("""fun mine\(\)[\s\S]*?Base64\.getDecoder\(\)\.decode\(data\)""").containsMatchIn(repo))
        // Deleting removes the copy too, before the file (a listed song whose file is missing gets it written back).
        assertTrue("deleting removes the copy first",
            Regex("""remove\(KEY_BYTES \+ meta\.id\) }\s*File\(context\.filesDir, meta\.file\)\.delete\(\)""").containsMatchIn(repo))
    }

    /**
     * The email brief's settings are one phone-wide file with a key per child (so Android's backup can leave the grown-ups'
     * addresses out by its exact name): shared, carried by the progress export, and each child's key removed with them.
     */
    @Test fun theEmailSettingsAreSharedBackedUpByTheExportAndForgottenWithTheirProfile() {
        assertTrue("email" in ProgressFiles.NAMES && "email" in ProfileFiles.SHARED)
        assertEquals(EmailSettings.FILE, "email")
        assertTrue("email" in ProfileFiles.backupFiles(ProgressFiles.NAMES, listOf("owner", "p2")))
        fun source(name: String) = sources.first { it.name == name }.readText()
        assertTrue("deleting a profile forgets its email settings",
            Regex("""fun delete\(id: String\)[\s\S]*?EmailSettings\.forget\(app, id\)""").containsMatchIn(source("Profiles.kt")))
    }
}
