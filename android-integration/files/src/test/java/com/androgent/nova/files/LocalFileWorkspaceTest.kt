package com.androgent.nova.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class LocalFileWorkspaceTest {
    @Test
    fun createsAndSearchesFilesInsideWorkspace() {
        val root = createTempDirectory("androgent_ws").toFile()
        try {
            val ws = LocalFileWorkspace(root)
            val created = ws.createTextFile("notes.txt", "offline agent")
            assertTrue(created.success)
            val matches = ws.searchFiles("notes")
            assertEquals(1, matches.size)
            assertEquals("offline agent", matches.first().readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun blocksPathTraversalAttempts() {
        val root = createTempDirectory("androgent_ws_sec").toFile()
        try {
            val ws = LocalFileWorkspace(root)
            val attempt = ws.createTextFile("../escape.txt", "blocked")
            assertFalse(attempt.success)
            assertEquals("PATH_TRAVERSAL_BLOCKED", attempt.errorCode)
            assertFalse(File(root.parentFile, "escape.txt").exists())
        } finally {
            root.deleteRecursively()
        }
    }
}
