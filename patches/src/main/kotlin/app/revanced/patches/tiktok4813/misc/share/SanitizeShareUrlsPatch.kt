package app.revanced.patches.tiktok4813.misc.share

import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.extensions.instructions
import app.revanced.patcher.extensions.string
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patches.tiktok4813.misc.extension.sharedExtensionPatch
import app.revanced.util.forEachInstructionAsSequence
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction35c
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lapp/revanced/extension/tiktok/share/ShareUrlSanitizer;"
private const val EXTRA_TEXT = "android.intent.extra.TEXT"

@Suppress("unused")
val sanitizeSharingLinksPatch = bytecodePatch(
    name = "Sanitize sharing links (48.1.3)",
    description = "Removes the tracking query parameters from shared links.",
) {
    dependsOn(sharedExtensionPatch)

    // Keep the patch visible in Manager's patch picker; it is tested on 48.1.3.
    compatibleWith("com.zhiliaoapp.musically")

    apply {
        println("RVStage: Sanitize sharing links scanning Intent calls")
        var patchedCalls = 0
        forEachInstructionAsSequence({ _, method, instruction, index ->
            if (instruction.opcode != Opcode.CONST_STRING || instruction.string != EXTRA_TEXT) {
                return@forEachInstructionAsSequence null
            }

            val keyRegister = (instruction as OneRegisterInstruction).registerA
            val instructions = method.instructions.toList()
            val putExtraIndex = (index + 1 until minOf(index + 12, instructions.size)).firstOrNull { candidate ->
                val call = instructions[candidate] as? Instruction35c ?: return@firstOrNull false
                val reference = call.reference as? MethodReference ?: return@firstOrNull false
                call.registerD == keyRegister &&
                    reference.definingClass == "Landroid/content/Intent;" &&
                    reference.name == "putExtra" &&
                    reference.parameterTypes == listOf("Ljava/lang/String;", "Ljava/lang/String;")
            } ?: return@forEachInstructionAsSequence null

            putExtraIndex
        }) { method, putExtraIndex ->
            val valueRegister = method.getInstruction<Instruction35c>(putExtraIndex).registerE
            method.addInstructions(
                putExtraIndex,
                """
                    invoke-static { v$valueRegister }, $EXTENSION_CLASS_DESCRIPTOR->sanitizeShareText(Ljava/lang/String;)Ljava/lang/String;
                    move-result-object v$valueRegister
                """,
            )
            patchedCalls++
        }

        check(patchedCalls > 0) { "No share text Intent calls were found" }
        println("RVStage: Sanitize sharing links patched $patchedCalls calls")
    }
}
