package app.revanced.patches.tiktok4813.misc

import app.revanced.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.ClassDef
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

private const val HIDDEN_DEX_PREFIX = "assets/revanced/dex/"

private fun removeHiddenDexAssets(apk: File) {
    val temporary = File(apk.parentFile, "${apk.name}.restore.tmp")
    temporary.delete()
    try {
        ZipFile(apk).use { input ->
            ZipOutputStream(temporary.outputStream()).use { output ->
                input.entries().asSequence()
                    .filterNot { it.name.startsWith(HIDDEN_DEX_PREFIX) }
                    .forEach { entry ->
                        val data = input.getInputStream(entry).use { it.readBytes() }
                        val outputEntry = ZipEntry(entry.name).apply {
                            time = entry.time
                            comment = entry.comment
                            extra = entry.extra
                            method = ZipEntry.STORED
                            size = data.size.toLong()
                            compressedSize = size
                            crc = CRC32().apply { update(data) }.value
                        }
                        output.putNextEntry(outputEntry)
                        output.write(data)
                        output.closeEntry()
                    }
            }
        }
        check(temporary.renameTo(apk)) { "Failed to remove hidden DEX assets" }
    } finally {
        temporary.delete()
    }
}

/**
 * Allows ReVanced Manager to patch a reduced-DEX TikTok input without warming
 * its global string cache for all 47 DEX files. Normal standalone APKs do not
 * contain hidden DEX assets, so this finalizer is a no-op for them.
 */
val managerDexRestorePatch = bytecodePatch(
    name = "Manager reduced-DEX support",
    description = "Internal finalizer for Manager-ready reduced-DEX TikTok APKs.",
    use = false,
) {
    compatibleWith("com.zhiliaoapp.musically")

    afterDependents {
        val apkField = this::class.java.getDeclaredField("apkFile")
        apkField.isAccessible = true
        val apk = apkField.get(this) as File

        val hasHiddenDex = ZipFile(apk).use { zip ->
            zip.entries().asSequence().any {
                it.name.startsWith(HIDDEN_DEX_PREFIX) && it.name.endsWith(".dex")
            }
        }
        if (!hasHiddenDex) return@afterDependents

        val clearCache = classDefs.javaClass.getDeclaredMethod("clearCache\$patcher")
        clearCache.isAccessible = true
        clearCache.invoke(classDefs)
        System.gc()

        val backingSetField = classDefs.javaClass.getDeclaredField("classDefs")
        backingSetField.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val backingSet = backingSetField.get(classDefs) as MutableSet<ClassDef>
        val knownTypes = backingSet.mapTo(hashSetOf()) { it.type }

        var restored = 0
        ZipFile(apk).use { zip ->
            zip.entries().asSequence()
                .filter { it.name.startsWith(HIDDEN_DEX_PREFIX) && it.name.endsWith(".dex") }
                .sortedBy { it.name }
                .forEach { entry ->
                    zip.getInputStream(entry).use { stream ->
                        val dex = DexBackedDexFile(null, stream.readBytes())
                        dex.classes.forEach { classDef ->
                            if (knownTypes.add(classDef.type)) {
                                backingSet += classDef
                                restored++
                            }
                        }
                    }
                }
        }

        check(restored > 0) { "No hidden TikTok classes were restored" }
        removeHiddenDexAssets(apk)
        println("RVManager: restored $restored hidden classes")
    }
}
