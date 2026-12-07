package app.revanced.patches.tiktok.misc.login.fixgoogle

import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.ResourcePatchContext
import app.revanced.patcher.patch.rawResourcePatch
import app.revanced.patches.tiktok.misc.asRawResource
import java.io.File
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

internal const val MICROG_PACKAGE = "app.revanced.android.gms"
internal const val MICROG_SPOOF_NAME_KEY = "$MICROG_PACKAGE.SPOOFED_PACKAGE_NAME"
internal const val MICROG_SPOOF_SIGNATURE_KEY = "$MICROG_PACKAGE.SPOOFED_PACKAGE_SIGNATURE"
internal const val TIKTOK_SIGNATURE_SHA1 = "d79f7cb8509a5e7e71c4f2afcfb75ea8c87177ca"

private fun deflatedSize(data: ByteArray, method: Int): Int {
    if (method == ZipEntry.STORED) return data.size
    val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
    return try {
        deflater.setInput(data)
        deflater.finish()
        val buffer = ByteArray(8192)
        var size = 0
        while (!deflater.finished()) size += deflater.deflate(buffer)
        size
    } finally {
        deflater.end()
    }
}

private fun ResourcePatchContext.patchApkManifest() {
    val apkFileField = this::class.java.getDeclaredField("apkFile")
    apkFileField.isAccessible = true
    val apk = apkFileField.get(this) as File
    val temporary = File(apk.parentFile, "${apk.name}.microg.tmp")
    temporary.delete()

    try {
        ZipFile(apk).use { input ->
            ZipOutputStream(temporary.outputStream()).use { output ->
                input.entries().asSequence().forEach { entry ->
                    val data = input.getInputStream(entry).use { stream ->
                        if (entry.name == "AndroidManifest.xml") {
                            addMicroGSpoofMetadata(stream.readBytes())
                        } else {
                            stream.readBytes()
                        }
                    }
                    val outputEntry = ZipEntry(entry.name).apply {
                        time = entry.time
                        comment = entry.comment
                        extra = entry.extra
                        method = entry.method
                        size = data.size.toLong()
                        compressedSize = deflatedSize(data, entry.method).toLong()
                        crc = CRC32().apply { update(data) }.value
                    }
                    output.putNextEntry(outputEntry)
                    output.write(data)
                    output.closeEntry()
                }
            }
        }
        if (!temporary.renameTo(apk)) throw PatchException("Failed to replace ${apk.name}")
    } finally {
        temporary.delete()
    }
}

val fixGoogleLoginResourcePatch = rawResourcePatch {
    apply { patchApkManifest() }
}.asRawResource()
