package com.azurekiln.qflistudio.toolchain

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.CRC32
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/**
 * Strict read-only ZIP admission for declared installed-payload archives.
 *
 * Rejects encrypted entries, data descriptors, ZIP64, unsupported compression methods, unknown
 * creator systems, type-bearing Unix modes other than regular/directory, permission-only or
 * setuid/setgid/sticky bits, conflicting local/central headers, duplicate names, non-ASCII names
 * without the UTF-8 flag, and non-canonical or escaping member names. Regular member bytes are
 * CRC32 and actual-length verified. Decoding never extracts to the host filesystem.
 */
internal object ToolchainPayloadArchive {
    internal class Entry internal constructor(
        val name: String,
        val isDirectory: Boolean,
        val declaredSize: Long,
        val compressedSize: Long,
        val compressionMethod: Int,
        internal val dataOffset: Int,
        internal val crc32: Int,
    )

    internal class Failure(val reason: ToolchainInstalledPayloadResult.Reason) : RuntimeException(null, null, false, false)

    private const val MAX_ENTRIES = 100_000
    private const val MAX_ARCHIVE_BYTES: Long = 2L * 1024L * 1024L * 1024L
    private const val EOCD_SIG = 0x06054b50
    private const val CENTRAL_SIG = 0x02014b50
    private const val LOCAL_SIG = 0x04034b50
    private const val S_IFMT = 0xf000
    private const val S_IFREG = 0x8000
    private const val S_IFDIR = 0x4000

    internal fun entries(archive: ByteArray): List<Entry> {
        if (archive.isEmpty() || archive.size.toLong() > MAX_ARCHIVE_BYTES) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
        val eocd = indexOfEocd(archive) ?: fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
        val entriesCount = readShort(archive, eocd + 10)
        val cdSize = readInt(archive, eocd + 12)
        val cdOffset = readInt(archive, eocd + 16)
        if (entriesCount == 0xffff || cdSize < 0 || cdOffset < 0) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
        if (cdOffset.toLong() + cdSize.toLong() != eocd.toLong()) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
        if (entriesCount > MAX_ENTRIES) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
        var position = cdOffset
        var seen = 0
        val names = HashSet<String>()
        val result = ArrayList<Entry>(minOf(entriesCount, 64))
        while (seen < entriesCount) {
            if (position + 46 > archive.size || readInt(archive, position) != CENTRAL_SIG) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            val creator = readShort(archive, position + 4)
            val flags = readShort(archive, position + 8)
            val method = readShort(archive, position + 10)
            val crc = readInt(archive, position + 16)
            val compressed = readInt(archive, position + 20)
            val uncompressed = readInt(archive, position + 24)
            val nameLength = readShort(archive, position + 28)
            val extraLength = readShort(archive, position + 30)
            val commentLength = readShort(archive, position + 32)
            val externalMode = readInt(archive, position + 38)
            val localOffset = readInt(archive, position + 42)
            if (flags and 0x0001 != 0 || flags and 0x0008 != 0) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            if (method != 0 && method != 8) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            if (compressed < 0 || uncompressed < 0 || localOffset < 0) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            if (creator != 0 && creator != 3) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            val nameStart = position + 46
            if (nameStart + nameLength + extraLength + commentLength > archive.size) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            val rawName = archive.copyOfRange(nameStart, nameStart + nameLength)
            val decoded = decodeName(rawName, flags and 0x0800 != 0) ?: fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            val isDirectory = decoded.endsWith("/")
            validateName(decoded, isDirectory)
            if (!names.add(decoded)) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            if (creator == 3) {
                val type = externalMode ushr 16 and S_IFMT
                if (type != 0 && type != S_IFREG && type != S_IFDIR) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
                if (externalMode and 0x7000 != 0) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
                if (type == S_IFDIR && !isDirectory) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
                if (type == S_IFREG && isDirectory) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            }
            val dosBits = readShort(archive, position + 38) and 0xff
            if (dosBits and 0x08 != 0 || dosBits and 0xc0 != 0) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            if ((dosBits and 0x10 != 0) != isDirectory) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            if (isDirectory && (uncompressed != 0 || crc != 0)) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            if (localOffset + 30 > archive.size || readInt(archive, localOffset) != LOCAL_SIG) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            if (readShort(archive, localOffset + 6) != flags || readShort(archive, localOffset + 8) != method) {
                fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            }
            val localNameLength = readShort(archive, localOffset + 26)
            val localExtraLength = readShort(archive, localOffset + 28)
            if (localNameLength != nameLength || readInt(archive, localOffset + 14) != crc) {
                fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            }
            val localNameStart = localOffset + 30
            if (localNameStart + localNameLength > archive.size) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            for (index in 0 until nameLength) {
                if (archive[localNameStart + index] != rawName[index]) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            }
            val dataOffset = localNameStart + localNameLength + localExtraLength
            if (dataOffset.toLong() + compressed.toLong() > cdOffset.toLong()) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            if (method == 0 && compressed != uncompressed) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            result += Entry(decoded, isDirectory, uncompressed.toLong(), compressed.toLong(), method, dataOffset, crc)
            position = nameStart + nameLength + extraLength + commentLength
            seen++
        }
        if (position != cdOffset + cdSize) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
        return result
    }

    internal fun entry(archive: ByteArray, entries: List<Entry>, name: String): Entry =
        entries.firstOrNull { it.name == name && !it.isDirectory } ?: fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)

    /**
     * Streams actual decoded bytes; declared size is only an early overflow check. Actual output
     * count must equal the declared size and CRC32 must match, otherwise the bytes are discarded.
     */
    internal fun decode(archive: ByteArray, entry: Entry, maxBytes: Long): ByteArray {
        if (entry.isDirectory || maxBytes < 0 || entry.declaredSize > maxBytes) fail(ToolchainInstalledPayloadResult.Reason.PAYLOAD_TOO_LARGE)
        val compressed = archive.copyOfRange(entry.dataOffset, entry.dataOffset + entry.compressedSize.toInt())
        val output = ByteArrayOutputStream()
        val crc = CRC32()
        var produced = 0L
        try {
            val stream = when (entry.compressionMethod) {
                0 -> ByteArrayInputStream(compressed)
                8 -> InflaterInputStream(ByteArrayInputStream(compressed), Inflater(true), 8192)
                else -> fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            }
            stream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue
                    produced += count
                    if (produced > maxBytes || produced > entry.declaredSize) fail(ToolchainInstalledPayloadResult.Reason.PAYLOAD_TOO_LARGE)
                    if (produced > ToolchainInstalledPayloadLimits.MAX_DECODED_SELECTED_BYTES) fail(ToolchainInstalledPayloadResult.Reason.PAYLOAD_TOO_LARGE)
                    crc.update(buffer, 0, count)
                    output.write(buffer, 0, count)
                }
            }
        } catch (failure: Failure) {
            throw failure
        } catch (_: Exception) {
            fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
        }
        if (produced != entry.declaredSize) fail(ToolchainInstalledPayloadResult.Reason.PAYLOAD_TOO_LARGE)
        if (crc.value.toInt() != entry.crc32) fail(ToolchainInstalledPayloadResult.Reason.PAYLOAD_INTEGRITY)
        return output.toByteArray()
    }

    private fun decodeName(raw: ByteArray, utf8Flag: Boolean): String? {
        if (raw.isEmpty()) return null
        for (value in raw) {
            val byte = value.toInt() and 0xff
            if (!utf8Flag && byte >= 0x80) return null
            if (byte == 0) return null
        }
        return try {
            val text = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(raw)).toString()
            if ('\uFFFD' in text && String(raw, StandardCharsets.UTF_8) != text) null else text
        } catch (_: Exception) {
            null
        }
    }

    private fun validateName(name: String, isDirectory: Boolean) {
        val stem = if (isDirectory) name.substring(0, name.length - 1) else name
        if (stem.isEmpty()) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
        val encodedSize = utf8Length(stem) + if (isDirectory) 1 else 0
        if (encodedSize > 240) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
        if (name.startsWith('/') || '\\' in name || ':' in name) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
        if (name.any { it.code < 0x20 || it.code == 0x7f }) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
        if (isDirectory && name.indexOf('/', name.length - 1) != name.length - 1) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
        val components = stem.split('/')
        if (components.any { it.isEmpty() || it == "." || it == ".." }) fail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
    }

    private fun utf8Length(text: String): Int {
        var bytes = 0
        var index = 0
        while (index < text.length) {
            val character = text[index]
            bytes += when {
                Character.isHighSurrogate(character) -> { index++; 4 }
                character.code <= 0x7f -> 1
                character.code <= 0x7ff -> 2
                else -> 3
            }
            index++
        }
        return bytes
    }

    private fun indexOfEocd(bytes: ByteArray): Int? {
        val limit = maxOf(0, bytes.size - 22 - 0xFFFF)
        var position = bytes.size - 22
        while (position >= limit) {
            if (readInt(bytes, position) == EOCD_SIG) return position
            position--
        }
        return null
    }

    private fun fail(reason: ToolchainInstalledPayloadResult.Reason): Nothing = throw Failure(reason)

    private fun readInt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xff) or
            ((bytes[offset + 1].toInt() and 0xff) shl 8) or
            ((bytes[offset + 2].toInt() and 0xff) shl 16) or
            ((bytes[offset + 3].toInt() and 0xff) shl 24)

    private fun readShort(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xff) or ((bytes[offset + 1].toInt() and 0xff) shl 8)
}
