package app.revanced.patches.tiktok4813.misc

import app.revanced.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.DexFile
import com.android.tools.smali.dexlib2.writer.pool.DexPool
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

private const val HIDDEN_DEX_PREFIX = "assets/revanced/dex/"

private fun File.dexIndex() = name.removePrefix("classes").removeSuffix(".dex").toIntOrNull() ?: 1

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
 * Rebuilds a reduced-DEX Manager input one original DEX at a time. The full
 * DEX set is added as raw resources, which the APK writer applies after the
 * small DEX set produced by Patcher. Normal standalone APKs are unaffected.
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

        val hiddenEntries = ZipFile(apk).use { zip ->
            zip.entries().asSequence()
                .filter { it.name.startsWith(HIDDEN_DEX_PREFIX) && it.name.endsWith(".dex") }
                .sortedBy { File(it.name).dexIndex() }
                .map { it.name }
                .toList()
        }
        if (hiddenEntries.isEmpty()) return@afterDependents

        val clearCache = classDefs.javaClass.getDeclaredMethod("clearCache\$patcher")
        clearCache.isAccessible = true
        clearCache.invoke(classDefs)
        System.gc()

        val patchedPathField = this::class.java.getDeclaredField("patchedFilesPath")
        patchedPathField.isAccessible = true
        val patchedPath = patchedPathField.get(this) as File
        val decodedApkPath = File(patchedPath.parentFile, "apk")
        check(decodedApkPath.isDirectory) { "Decoded APK directory not found" }
        decodedApkPath.listFiles { file -> file.name.startsWith("classes") && file.name.endsWith(".dex") }
            ?.forEach { it.delete() }

        val visibleByType = classDefs.associateByTo(linkedMapOf()) { it.type }
        val replacedTypes = hashSetOf<String>()
        var outputDexCount = 0
        var opcodes: Opcodes? = null

        fun writeBatch(classes: Set<ClassDef>, batchOpcodes: Opcodes) {
            if (classes.isEmpty()) return
            val dex = object : DexFile {
                override fun getClasses() = classes
                override fun getOpcodes() = batchOpcodes
            }
            outputDexCount++
            val targetName = if (outputDexCount == 1) "classes.dex" else "classes$outputDexCount.dex"
            DexPool.writeTo(File(decodedApkPath, targetName).absolutePath, dex)
        }

        ZipFile(apk).use { zip ->
            hiddenEntries.forEach { entryName ->
                val originalDex = zip.getInputStream(zip.getEntry(entryName)).use { stream ->
                    DexBackedDexFile(null, stream.readBytes())
                }
                val currentOpcodes = originalDex.opcodes
                if (opcodes == null) opcodes = currentOpcodes
                val classes = originalDex.classes.mapTo(linkedSetOf()) { original ->
                    val replacement = visibleByType[original.type]
                    if (replacement != null) replacedTypes += original.type
                    replacement ?: original
                }
                writeBatch(classes, currentOpcodes)
            }
        }

        val newClasses = visibleByType.entries
            .filterNot { it.key in replacedTypes }
            .mapTo(linkedSetOf()) { it.value }
        writeBatch(newClasses, checkNotNull(opcodes))

        File(decodedApkPath, HIDDEN_DEX_PREFIX).deleteRecursively()
        removeHiddenDexAssets(apk)
        check(outputDexCount > 1) { "Full TikTok DEX output was not generated" }
        println("RVManager: rebuilt $outputDexCount full DEX files; added ${newClasses.size} extension classes")
    }
}
