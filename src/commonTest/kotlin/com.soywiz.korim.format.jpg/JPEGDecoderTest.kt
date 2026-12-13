// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.soywiz.korim.format.jpg

import korlibs.image.bitmap.Bitmap32
import korlibs.image.color.RGBA
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JPEGDecoderTest {
    @Test
    fun imageFormatRoundTripsAnExifOrientedImage() {
        val oriented = JPEG.decode(withApp1(exif(6))).toBMP32()
        assertDimensions(oriented, HEIGHT, WIDTH, "EXIF decode")
        val roundTrip = JPEG.decode(JPEG.encode(oriented)).toBMP32()
        assertDimensions(roundTrip, HEIGHT, WIDTH, "JPEG round trip")
    }

    @Test
    fun decodesWithoutApp1() {
        assertDimensions(original, WIDTH, HEIGHT, "No APP1")
        for ((expected, actual) in listOf(32, 96, 160, 224).zip(corners(original))) {
            assertTrue(abs(expected - actual.r) <= 3, "Expected corner gray level $expected, got ${actual.r}")
        }
    }

    @Test
    fun leavesOrientation1Unchanged() = assertOrientation(1, WIDTH, HEIGHT, 0, 1, 2, 3)

    @Test
    fun mirrorsOrientation2Horizontally() = assertOrientation(2, WIDTH, HEIGHT, 1, 0, 3, 2)

    @Test
    fun rotatesOrientation3By180Degrees() = assertOrientation(3, WIDTH, HEIGHT, 3, 2, 1, 0)

    @Test
    fun mirrorsOrientation4Vertically() = assertOrientation(4, WIDTH, HEIGHT, 2, 3, 0, 1)

    @Test
    fun transposesOrientation5() = assertOrientation(5, HEIGHT, WIDTH, 0, 2, 1, 3)

    @Test
    fun rotatesOrientation6Clockwise() = assertOrientation(6, HEIGHT, WIDTH, 2, 0, 3, 1)

    @Test
    fun reflectsOrientation7AcrossTheAntiDiagonal() = assertOrientation(7, HEIGHT, WIDTH, 3, 1, 2, 0)

    @Test
    fun rotatesOrientation8Counterclockwise() = assertOrientation(8, HEIGHT, WIDTH, 1, 3, 0, 2)

    @Test
    fun ignoresMalformedOrUnsupportedApp1() {
        val valid = exif(6)
        val cases =
            listOf(
                "Empty APP1" to byteArrayOf(),
                "Missing Exif signature terminator" to valid.copyOf().apply { this[5] = 1 },
                "Truncated TIFF header" to valid.copyOf(13),
                "Invalid byte order" to valid.copyOf().apply { this[6] = 0x4D },
                "Invalid TIFF marker" to valid.copyOf().apply { this[8] = 0 },
                "IFD offset inside TIFF header" to valid.copyOf().apply { this[10] = 6 },
                "IFD offset outside APP1" to valid.copyOf().apply { this[10] = 64 },
                "Unsigned IFD offset too large" to valid.copyOf().apply { this[13] = 0x80.toByte() },
                "Truncated IFD entry count" to valid.copyOf(15),
                "Truncated IFD entry" to valid.copyOf(27),
                "Missing next-IFD pointer" to valid.copyOf(28),
                "IFD entry count exceeds APP1" to valid.copyOf().apply { this[14] = 2 },
                "No orientation tag" to valid.copyOf().apply { this[16] = 0 },
                "Orientation is not a SHORT" to valid.copyOf().apply { this[18] = 4 },
                "Orientation count is not one" to valid.copyOf().apply { this[23] = 1 },
                "Orientation below range" to exif(0),
                "Orientation above range" to exif(9),
                "Orientation high byte must not be ignored" to exif(0x106),
            )
        for ((description, payload) in cases) {
            val data = withApp1(payload)
            val decoded = JPEGDecoder.decode(data)
            assertDimensions(decoded, WIDTH, HEIGHT, description)
            assertContentEquals(original.extractBytes(), decoded.extractBytes(), description)
            assertEquals(JPEGDecoder.ImageInfo(WIDTH, HEIGHT), JPEGDecoder.decodeInfo(data), description)
        }
    }

    @Test
    fun findsOrientationAfterNonExifApp1() {
        val decoded = JPEGDecoder.decode(withApp1("XMP".encodeToByteArray(), exif(6)))
        assertDimensions(decoded, HEIGHT, WIDTH, "Orientation after non-Exif APP1")
        assertEquals(corners(original).let { listOf(it[2], it[0], it[3], it[1]) }, corners(decoded))
    }

    private fun assertOrientation(
        orientation: Int,
        width: Int,
        height: Int,
        vararg expectedCorners: Int,
    ) {
        val originalCorners = corners(original)
        for (littleEndian in listOf(true, false)) {
            val description = "Orientation $orientation (${if (littleEndian) "little" else "big"} endian)"
            val data = withApp1(exif(orientation, littleEndian))
            val decoded = JPEGDecoder.decode(data)
            assertDimensions(decoded, width, height, description)
            assertEquals(expectedCorners.map { originalCorners[it] }, corners(decoded), description)
            assertEquals(JPEGDecoder.ImageInfo(width, height), JPEGDecoder.decodeInfo(data), description)
            if (orientation == 1) {
                assertContentEquals(original.extractBytes(), decoded.extractBytes(), description)
            }
        }
    }

    private fun assertDimensions(
        bitmap: Bitmap32,
        width: Int,
        height: Int,
        description: String,
    ) {
        assertEquals(width, bitmap.width, "$description width")
        assertEquals(height, bitmap.height, "$description height")
    }

    private fun corners(bitmap: Bitmap32): List<RGBA> =
        listOf(
            bitmap.getRgba(0, 0),
            bitmap.getRgba(bitmap.width - 1, 0),
            bitmap.getRgba(0, bitmap.height - 1),
            bitmap.getRgba(bitmap.width - 1, bitmap.height - 1),
        )

    private fun exif(
        orientation: Int,
        littleEndian: Boolean = true,
    ): ByteArray {
        val tiffStart = 6
        val ifdOffset = if (littleEndian) 8 else 12
        val ifd = tiffStart + ifdOffset
        val entryCount = if (littleEndian) 1 else 2
        val firstEntry = ifd + 2
        val entry = firstEntry + (entryCount - 1) * 12
        val payload = ByteArray(entry + 12 + 4)
        byteArrayOf(0x45, 0x78, 0x69, 0x66, 0, 0).copyInto(payload) // Exif\0\0

        fun write(
            offset: Int,
            value: Int,
            size: Int,
        ) {
            for (index in 0 until size) {
                val shift = 8 * if (littleEndian) index else size - 1 - index
                payload[offset + index] = (value ushr shift).toByte()
            }
        }

        write(tiffStart, if (littleEndian) 0x4949 else 0x4D4D, 2)
        write(tiffStart + 2, 42, 2)
        write(tiffStart + 4, ifdOffset, 4)
        write(ifd, entryCount, 2)
        if (entryCount == 2) {
            write(firstEntry, 0x0100, 2) // TIFF ImageWidth precedes Orientation
            write(firstEntry + 2, 3, 2)
            write(firstEntry + 4, 1, 4)
            write(firstEntry + 8, WIDTH, 2)
        }
        write(entry, 0x0112, 2)
        write(entry + 2, 3, 2) // TIFF SHORT
        write(entry + 4, 1, 4)
        write(entry + 8, orientation, 2)
        return payload
    }

    private fun withApp1(vararg payloads: ByteArray): ByteArray {
        val segments =
            payloads.map { payload ->
                val length = payload.size + 2
                byteArrayOf(0xFF.toByte(), 0xE1.toByte(), (length shr 8).toByte(), length.toByte()) + payload
            }
        return jpeg.copyOfRange(0, 2) + segments.fold(byteArrayOf()) { bytes, segment -> bytes + segment } +
            jpeg.copyOfRange(2, jpeg.size)
    }

    private companion object {
        const val WIDTH = 24
        const val HEIGHT = 16

        val jpeg by lazy {
            val bitmap = Bitmap32(WIDTH, HEIGHT, premultiplied = false)
            for (y in 0 until HEIGHT) {
                for (x in 0 until WIDTH) {
                    val gray = 32 + (if (x < 8) 0 else 64) + (if (y < 8) 0 else 128)
                    bitmap.setRgba(x, y, RGBA(gray, gray, gray, 255))
                }
            }
            JPEGEncoder.encode(bitmap, quality = 100)
        }

        val original by lazy { JPEGDecoder.decode(jpeg) }
    }
}
