package app.revanced.patches.tiktok4813.misc.settings

import app.revanced.patcher.extensions.ExternalLabel
import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.extensions.addInstructionsWithLabels
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.extensions.instructions
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patches.tiktok4813.misc.extension.sharedExtensionPatch
import app.revanced.util.findFreeRegister
import app.revanced.util.indexOfFirstInstruction
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lapp/revanced/extension/tiktok/settings/TikTokActivityHook;"

val settingsPatch = bytecodePatch(
    name = "Settings (48.1.3)",
    description = "Adds ReVanced settings to TikTok.",
) {
    dependsOn(sharedExtensionPatch, app.revanced.patches.tiktok4813.misc.managerDexRestorePatch)

    // Keep the patch visible in Manager's patch picker; it is tested on 48.1.3.
    compatibleWith("com.zhiliaoapp.musically")

    apply {
        // Recent TikTok versions use Compose for the root settings screen.
        // Wrap only the root view and keep the original screen below our entry.
        settingsComposeOnCreateViewMethod.apply {
            instructions.filter { it.opcode == Opcode.RETURN_OBJECT }
                .sortedByDescending { it.location.index }
                .forEach { returnInstruction ->
                    val viewRegister = (returnInstruction as OneRegisterInstruction).registerA
                    addInstructions(
                        returnInstruction.location.index,
                        """
                            invoke-static { p0, v$viewRegister }, $EXTENSION_CLASS_DESCRIPTOR->wrapSettingsView(Ljava/lang/Object;Landroid/view/View;)Landroid/view/View;
                            move-result-object v$viewRegister
                        """,
                    )
                }
        }

        // Initialize the settings menu once our entry is clicked.
        adPersonalizationActivityOnCreateMethod.apply {
            val initializeSettingsIndex = indexOfFirstInstruction(Opcode.INVOKE_SUPER) + 1
            val thisRegister = getInstruction<FiveRegisterInstruction>(initializeSettingsIndex - 1).registerC
            val usableRegister = findFreeRegister(initializeSettingsIndex, thisRegister)

            addInstructionsWithLabels(
                initializeSettingsIndex,
                """
                    invoke-static { v$thisRegister }, $EXTENSION_CLASS_DESCRIPTOR->initialize(Lcom/bytedance/ies/ugc/aweme/commercialize/compliance/personalization/AdPersonalizationActivity;)Z
                    move-result v$usableRegister
                    if-eqz v$usableRegister, :do_not_open
                    return-void
                """,
                ExternalLabel("do_not_open", getInstruction(initializeSettingsIndex)),
            )
        }
    }
}
