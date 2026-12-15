package app.revanced.patches.tiktok4813.interaction.speed

import app.revanced.patcher.extensions.ExternalLabel
import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.extensions.addInstructionsWithLabels
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.extensions.instructions
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patches.tiktok4813.shared.onRenderFirstFrameMethod
import app.revanced.util.returnEarly
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

@Suppress("unused")
val playbackSpeedPatch = bytecodePatch(
    name = "Playback speed (48.1.3)",
    description = "Enables the playback speed option for all videos and " +
        "retains the speed configurations in between videos.",
) {
    // Keep the patch visible in Manager's patch picker; it is tested on 48.1.3.
    compatibleWith("com.zhiliaoapp.musically")

    dependsOn(
        app.revanced.patches.tiktok4813.misc.extension.sharedExtensionPatch,
        app.revanced.patches.tiktok4813.misc.managerDexRestorePatch,
    )

    apply {
        val (speedValueMethod, speedMultiplierMethod) = getSpeedMethod.instructions
            .filterIsInstance<ReferenceInstruction>()
            .filter { it.opcode == Opcode.INVOKE_STATIC }
            .mapNotNull { it.reference as? MethodReference }
            .filter {
                it.returnType == "F" &&
                    it.parameterTypes.singleOrNull() == "Lcom/ss/android/ugc/aweme/feed/model/Aweme;"
            }
            .distinctBy { it.toString() }
            .also { require(it.size == 2) { "Expected speed value and multiplier methods, got $it" } }

        getSpeedMethod.addInstructions(
            0,
            """
                invoke-virtual { p0 }, Lcom/ss/android/ugc/aweme/feed/panel/BaseListFragmentPanel;->LIZLLL()Lcom/ss/android/ugc/aweme/feed/model/Aweme;
                move-result-object v0
                invoke-static { v0 }, $speedValueMethod
                move-result v0
                invoke-static { v0 }, Lapp/revanced/extension/tiktok/speed/PlaybackSpeedPatch;->rememberPlaybackSpeed(F)V
            """,
        )

        // TikTok 48.1.3 applies the saved speed through PlayerController directly.
        onRenderFirstFrameMethod.addInstructionsWithLabels(
            0,
            """
                invoke-virtual { p0 }, Lcom/ss/android/ugc/aweme/feed/panel/BaseListFragmentPanel;->LIZLLL()Lcom/ss/android/ugc/aweme/feed/model/Aweme;
                move-result-object v0
                invoke-static { }, Lapp/revanced/extension/tiktok/speed/PlaybackSpeedPatch;->getPlaybackSpeed()F
                move-result v1
                invoke-static { v0 }, $speedMultiplierMethod
                move-result v2
                mul-float/2addr v1, v2
                iget-object v0, p0, Lcom/ss/android/ugc/aweme/feed/panel/BaseListFragmentPanel;->LLLLLLZ:Lcom/ss/android/ugc/aweme/feed/controller/I18nPlayerController;
                if-eqz v0, :revanced_no_controller
                invoke-virtual { v0, v1 }, Lcom/ss/android/ugc/aweme/feed/controller/PlayerController;->LIZ(F)V
            """,
            ExternalLabel("revanced_no_controller", onRenderFirstFrameMethod.getInstruction(0)),
        )

        playbackSpeedAvailabilityMethod.returnEarly(true)
    }
}
