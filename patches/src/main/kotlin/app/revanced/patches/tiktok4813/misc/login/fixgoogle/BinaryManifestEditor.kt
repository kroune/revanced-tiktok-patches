package app.revanced.patches.tiktok4813.misc.login.fixgoogle

import app.revanced.patcher.patch.PatchException
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val RES_STRING_POOL = 0x0001
private const val RES_XML_START_ELEMENT = 0x0102
private const val RES_XML_END_ELEMENT = 0x0103
private const val RES_VALUE_STRING = 0x03
private const val NO_INDEX = -1

private const val AUTOMATIC_SCREEN_REPORTING = "google_analytics_automatic_screen_reporting_enabled"
private const val CAST_OPTIONS = "com.google.android.gms.cast.framework.OPTIONS_PROVIDER_CLASS_NAME"
private const val CAST_PROVIDER = "com.ss.chromecast.source.impl.CastOptionsProvider"
private const val LIVE_WALLPAPER_QUERY = "com.zhiliao.musically.livewallpaper"
private const val MUSICALY_PACKAGE = "com.zhiliaoapp.musically"

private fun ByteArray.buffer() = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN)
private fun ByteArray.chunkType(offset: Int) = buffer().getShort(offset).toInt() and 0xffff
private fun ByteArray.chunkSize(offset: Int) = buffer().getInt(offset + 4)

private class StringPool(val manifest: ByteArray) {
    val size = manifest.chunkSize(8)
    val count = manifest.buffer().getInt(16)
    val dataStart = 8 + manifest.buffer().getInt(28)
    val offsets = IntArray(count) { manifest.buffer().getInt(8 + 28 + it * 4) }
    val strings = offsets.map { offset ->
        val start = dataStart + offset
        val chars = manifest.buffer().getShort(start).toInt() and 0xffff
        String(manifest, start + 2, chars * 2, Charsets.UTF_16LE)
    }

    init {
        require(manifest.buffer().getInt(20) == 0) { "Only UTF-16 manifest string pools are supported" }
        require(manifest.buffer().getInt(24) == 0) { "Styled manifest string pools are unsupported" }
    }

    fun indexOf(value: String) = strings.indexOf(value).also {
        require(it >= 0) { "Manifest string not found: $value" }
    }

    fun replace(index: Int, value: String) {
        val offset = dataStart + offsets[index]
        val oldLength = manifest.buffer().getShort(offset).toInt() and 0xffff
        require(value.length <= oldLength) { "Replacement string is too long: $value" }
        val bytes = value.toByteArray(Charsets.UTF_16LE)
        manifest.buffer().putShort(offset, value.length.toShort())
        bytes.copyInto(manifest, offset + 2)
        manifest.buffer().putShort(offset + 2 + bytes.size, 0)
    }
}

private class ManifestElements(val manifest: ByteArray, val pool: StringPool) {
    private var screenReportingEntries = 0
    private var signatureEntryWritten = false

    private fun attributeValue(offset: Int): String? {
        val rawIndex = manifest.buffer().getInt(offset + 8)
        if (rawIndex != NO_INDEX) return pool.strings[rawIndex]
        if (manifest[offset + 15].toInt() and 0xff != RES_VALUE_STRING) return null
        return pool.strings[manifest.buffer().getInt(offset + 16)]
    }

    private fun setString(offset: Int, stringIndex: Int) {
        val buffer = manifest.buffer()
        buffer.putInt(offset + 8, stringIndex)
        manifest[offset + 15] = RES_VALUE_STRING.toByte()
        buffer.putInt(offset + 16, stringIndex)
    }

    private fun editElement(position: Int, parents: List<String>) {
        if (pool.strings[manifest.buffer().getInt(position + 20)] != "meta-data" ||
            parents.lastOrNull() != "application"
        ) return

        val attributeStart = manifest.buffer().getShort(position + 24).toInt() and 0xffff
        val attributeSize = manifest.buffer().getShort(position + 26).toInt() and 0xffff
        val attributeCount = manifest.buffer().getShort(position + 28).toInt() and 0xffff
        val attributes = position + 16 + attributeStart
        val attributesByName = (0 until attributeCount).associate { index ->
            val offset = attributes + index * attributeSize
            pool.strings[manifest.buffer().getInt(offset + 4)] to offset
        }

        when (attributesByName["name"]?.let(::attributeValue)) {
            AUTOMATIC_SCREEN_REPORTING -> {
                attributesByName["value"]?.let { setString(it, pool.indexOf(MUSICALY_PACKAGE)) }
                screenReportingEntries++
            }
            CAST_OPTIONS -> signatureEntryWritten = true
        }
    }

    fun edit(start: Int) {
        val parents = mutableListOf<String>()
        var position = start
        while (position < manifest.size) {
            val size = manifest.chunkSize(position)
            require(size > 0) { "Invalid XML chunk at $position" }
            when (manifest.chunkType(position)) {
                RES_XML_START_ELEMENT -> {
                    editElement(position, parents)
                    parents += pool.strings[manifest.buffer().getInt(position + 20)]
                }
                RES_XML_END_ELEMENT -> if (parents.isNotEmpty()) parents.removeLast()
            }
            position += size
        }
        check(screenReportingEntries == 2) { "Expected both analytics metadata entries" }
        check(signatureEntryWritten) { "Cast options metadata entry not found" }
    }
}

fun addMicroGSpoofMetadata(manifest: ByteArray): ByteArray {
    try {
        require(manifest.chunkSize(0) == manifest.size) { "Invalid AndroidManifest.xml" }
        require(manifest.chunkType(8) == RES_STRING_POOL) { "Manifest string pool not found" }
        val pool = StringPool(manifest)
        val patchedMarkers = listOf(
            MICROG_SPOOF_NAME_KEY,
            MICROG_SPOOF_SIGNATURE_KEY,
            TIKTOK_SIGNATURE_SHA1,
            MICROG_PACKAGE,
        )
        if (patchedMarkers.all(pool.strings::contains)) return manifest

        // Reuse existing elements, so all XML chunk sizes and offsets stay unchanged.
        ManifestElements(manifest, pool).edit(8 + pool.size)
        pool.replace(pool.indexOf(AUTOMATIC_SCREEN_REPORTING), MICROG_SPOOF_NAME_KEY)
        pool.replace(pool.indexOf(CAST_OPTIONS), MICROG_SPOOF_SIGNATURE_KEY)
        pool.replace(pool.indexOf(CAST_PROVIDER), TIKTOK_SIGNATURE_SHA1)
        pool.replace(pool.indexOf(LIVE_WALLPAPER_QUERY), MICROG_PACKAGE)
        return manifest
    } catch (exception: Exception) {
        throw PatchException("Failed to patch binary AndroidManifest.xml", exception)
    }
}
