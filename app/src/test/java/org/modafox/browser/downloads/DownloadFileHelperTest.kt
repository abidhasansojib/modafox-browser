package org.modafox.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadFileHelperTest {

    @Test
    fun detectExtFromMagicBytes_commonFormatsAndZipSubtypes() {
        assertEquals("png", DownloadFileHelper.detectExtFromMagicBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0, 0)))
        assertEquals("pdf", DownloadFileHelper.detectExtFromMagicBytes("%PDF-1.7".toByteArray()))
        assertEquals("avif", DownloadFileHelper.detectExtFromMagicBytes(byteArrayOf(0, 0, 0, 0x1C, 0x66, 0x74, 0x79, 0x70, 'a'.code.toByte(), 'v'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte())))
        assertEquals("heic", DownloadFileHelper.detectExtFromMagicBytes(byteArrayOf(0, 0, 0, 0x18, 0x66, 0x74, 0x79, 0x70, 'h'.code.toByte(), 'e'.code.toByte(), 'i'.code.toByte(), 'c'.code.toByte())))
        assertEquals("xz", DownloadFileHelper.detectExtFromMagicBytes(byteArrayOf(0xFD.toByte(), 0x37, 0x7A, 0x58, 0x5A, 0x00)))
        assertEquals("zst", DownloadFileHelper.detectExtFromMagicBytes(byteArrayOf(0x28, 0xB5.toByte(), 0x2F, 0xFD.toByte())))
        assertEquals("woff2", DownloadFileHelper.detectExtFromMagicBytes("wOF2abcd".toByteArray()))
        assertEquals("svg", DownloadFileHelper.detectExtFromMagicBytes("  <svg xmlns='http://www.w3.org/2000/svg'>".toByteArray()))

        val zipPrefix = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
        assertEquals("apk", DownloadFileHelper.detectExtFromMagicBytes(zipPrefix + "AndroidManifest.xml".toByteArray()))
        assertEquals("docx", DownloadFileHelper.detectExtFromMagicBytes(zipPrefix + "word/document.xml".toByteArray()))
        assertEquals("epub", DownloadFileHelper.detectExtFromMagicBytes(zipPrefix + "mimetypeapplication/epub+zip".toByteArray()))
        assertEquals("zip", DownloadFileHelper.detectExtFromMagicBytes(zipPrefix + "readme.txt".toByteArray()))

        assertNull(DownloadFileHelper.detectExtFromMagicBytes(byteArrayOf(1, 2, 3)))
    }
}
