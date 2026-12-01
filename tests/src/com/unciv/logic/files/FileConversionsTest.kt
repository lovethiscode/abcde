package com.unciv.logic.files

import com.badlogic.gdx.files.FileHandle
import org.junit.Assert.assertNull
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import com.unciv.json.json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.FilterOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.OutputStream
import org.junit.Test

class FileConversionsTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    @Test
    fun `base64 output stays compatible with java encoder`() {
        assertEquals("VW5jaXYgaU9TIFBPQw==", FileConversions.encode("Unciv iOS POC".toByteArray()))
    }

    @Test
    fun `gzip base64 output stays compatible with existing saves`() {
        val encoded = "H4sIAAAAAAAA/wvNS84sU8j0D1YI8HcGAIa8kI8NAAAA"

        assertEquals(encoded, FileConversions.zip("Unciv iOS POC"))
        assertEquals("Unciv iOS POC", FileConversions.unzip(encoded))
    }
    @Test
    fun `streamed JSON preserves existing plain and compressed bytes`() {
        val value = linkedMapOf("key" to "value", "second" to "存档")
        val expected = json().toJson(value)
        for (zipped in listOf(false, true)) {
            val file = FileHandle(temporaryFolder.newFile("save-$zipped"))
            FileConversions.writeJson(file, value, zipped)
            assertEquals(if (zipped) FileConversions.zip(expected) else expected, file.readString("UTF-8"))
        }
    }

    @Test
    fun `output close errors propagate for plain and compressed JSON`() {
        for (zipped in listOf(false, true)) {
            val file = object : FileHandle(temporaryFolder.newFile("failed-$zipped")) {
                override fun write(append: Boolean): OutputStream = object : FilterOutputStream(super.write(append)) {
                    override fun close() {
                        super.close()
                        throw IOException("close failed")
                    }
                }
            }
            assertThrows(IOException::class.java) { FileConversions.writeJson(file, "value", zipped) }
        }
    }

    @Test
    fun `every input stream closes when reading plain or compressed JSON`() {
        for (zipped in listOf(false, true)) {
            val file = TrackingReadHandle(temporaryFolder.newFile("read-$zipped"))
            file.writeString(if (zipped) FileConversions.zip("\"value\"") else "\"value\"", false)
            repeat(5) { assertEquals("value", FileConversions.readJson(file, String::class.java)) }
            assertTrue(file.closed.isNotEmpty())
            assertTrue("Unclosed streams for zip=$zipped: ${file.closed}", file.closed.all { it })
        }
    }

    @Test
    fun `every input stream closes after header or JSON parsing failure`() {
        for ((index, contents) in listOf("{broken", FileConversions.zip("{broken"),
            FileConversions.encode("not gzip".toByteArray())).withIndex()) {
            val file = TrackingReadHandle(temporaryFolder.newFile("corrupt-$index"))
            file.writeString(contents, false)
            assertThrows(Exception::class.java) { FileConversions.readJson(file, HashMap::class.java) }
            assertTrue(file.closed.isNotEmpty())
            assertTrue("Unclosed streams for case $index: ${file.closed}", file.closed.all { it })
        }
    }

    private class TrackingReadHandle(file: java.io.File) : FileHandle(file) {
        val closed = arrayListOf<Boolean>()
        override fun read(): java.io.InputStream {
            val index = closed.size
            closed.add(false)
            return object : FilterInputStream(super.read()) {
                override fun close() {
                    closed[index] = true
                    super.close()
                }
            }
        }
    }

    class Payload {
        var name = ""
        var number = 0
    }

    /** Tracks whether [close] was called */
    private class TrackingStream(bytes: ByteArray) : ByteArrayInputStream(bytes) {
        var closed = false
        override fun close() { closed = true; super.close() }
    }

    private fun payload(nameLength: Int) = Payload().apply { name = "x".repeat(nameLength); number = 42 }
    private fun plainJson(p: Payload): String = json().toJson(p)
    private fun stream(text: String): InputStream = ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))

    private fun assertRoundTrip(expected: Payload, actual: Payload?) {
        assertEquals(expected.name, actual!!.name)
        assertEquals(expected.number, actual.number)
    }

    @Test
    fun readsZippedJson() {
        val expected = payload(10)
        assertRoundTrip(expected, FileConversions.readJson(stream(FileConversions.zip(plainJson(expected))), Payload::class.java))
    }

    @Test
    fun readsPlainJsonShorterThanMarkWindow() {
        val expected = payload(10)
        assertRoundTrip(expected, FileConversions.readJson(stream(plainJson(expected)), Payload::class.java))
    }

    @Test
    fun readsPlainJsonLongerThanMarkWindow() {
        val expected = payload(5000)
        assertTrue(plainJson(expected).length > 1024)
        assertRoundTrip(expected, FileConversions.readJson(stream(plainJson(expected)), Payload::class.java))
    }

    @Test
    fun readsLargeZippedJson() {
        val expected = payload(2_000_000)
        assertRoundTrip(expected, FileConversions.readJson(stream(FileConversions.zip(plainJson(expected))), Payload::class.java))
    }

    @Test
    fun emptyStreamReturnsNull() {
        assertNull(FileConversions.readJson(stream(""), Payload::class.java))
    }

    @Test
    fun closesStream() {
        val zipped = TrackingStream(FileConversions.zip(plainJson(payload(10))).toByteArray())
        FileConversions.readJson(zipped, Payload::class.java)
        assertTrue(zipped.closed)

        val plain = TrackingStream(plainJson(payload(10)).toByteArray())
        FileConversions.readJson(plain, Payload::class.java)
        assertTrue(plain.closed)
    }

    private fun withTempFile(content: String, block: (FileHandle) -> Unit) {
        val file = File.createTempFile("FileConversionsTest", ".json")
        try {
            file.writeText(content, Charsets.UTF_8)
            block(FileHandle(file))
        } finally {
            file.delete()
        }
    }

    @Test
    fun readsZippedJsonFromFile() {
        val expected = payload(5000)
        withTempFile(FileConversions.zip(plainJson(expected))) {
            assertRoundTrip(expected, FileConversions.readJson(it, Payload::class.java))
        }
    }

    @Test
    fun readsPlainJsonFromFile() {
        val expected = payload(5000)
        withTempFile(plainJson(expected)) {
            assertRoundTrip(expected, FileConversions.readJson(it, Payload::class.java))
        }
    }

    @Test
    fun readsShortPlainJsonFromFile() {
        val expected = payload(10)
        withTempFile(plainJson(expected)) {
            assertRoundTrip(expected, FileConversions.readJson(it, Payload::class.java))
        }
    }

    @Test
    fun writeJsonThenReadJsonRoundTripsZippedAndPlain() {
        val expected = payload(5000)
        for (zip in listOf(true, false)) {
            val file = File.createTempFile("FileConversionsTest", ".json")
            try {
                val handle = FileHandle(file)
                FileConversions.writeJson(handle, expected, zip)
                assertRoundTrip(expected, FileConversions.readJson(handle, Payload::class.java))
            } finally {
                file.delete()
            }
        }
    }
}
