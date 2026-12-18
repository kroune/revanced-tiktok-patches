package app.revanced.patches.tiktok4813.interaction.seekbar

import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patches.tiktok4813.shared.mutable
import app.revanced.util.returnEarly

@Suppress("unused")
val showSeekbarPatch = bytecodePatch(
    name = "Show seekbar",
    description = "Shows progress bar for all video.",
) {
    compatibleWith(
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically",
    )

    dependsOn(app.revanced.patches.tiktok4813.misc.managerDexRestorePatch)

    apply {
        shouldShowSeekBarMethod().mutable().returnEarly(true)
        setSeekBarShowTypeMethod().mutable().apply {
            val typeRegister = implementation!!.registerCount - 1

            addInstructions(
                0,
                """
                    const/16 v$typeRegister, 0x64
                """,
            )
        }
    }
}
