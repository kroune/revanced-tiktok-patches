package app.revanced.patches.tiktok4813.misc

import app.revanced.patcher.patch.Patch
import app.revanced.patcher.patch.PatchType

/** Work around RawResourcePatchBuilder using RESOURCE in Patcher 22.0.0. */
internal fun Patch.asRawResource() = apply {
    val type = this::class.java.getDeclaredField("type")
    type.isAccessible = true
    type.set(this, PatchType.RAW_RESOURCE)
}
