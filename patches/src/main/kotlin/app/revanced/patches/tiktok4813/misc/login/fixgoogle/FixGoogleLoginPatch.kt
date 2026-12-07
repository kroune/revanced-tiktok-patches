package app.revanced.patches.tiktok4813.misc.login.fixgoogle

import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patches.tiktok4813.misc.extension.sharedExtensionPatch
import app.revanced.util.getReference
import app.revanced.util.indexOfFirstInstructionOrThrow
import app.revanced.util.returnEarly
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

@Suppress("unused")
val fixGoogleLoginPatch = bytecodePatch(
    name = "Fix Google login (48.1.3)",
    description = "Allows logging in with a Google account.",
) {
    dependsOn(
        sharedExtensionPatch,
        fixGoogleLoginResourcePatch,
        app.revanced.patches.tiktok4813.misc.managerDexRestorePatch,
    )

    compatibleWith(
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically",
    )

    apply {
        // TikTok disables Google login when its signature or GMS availability check fails.
        // Keep the provider available with both Google Play Services and microG.
        googleAuthAvailableMethod.returnEarly(true)

        // GoogleOneTapAuth was removed in newer TikTok versions (including 48.1.3).
        if (classDefs.any { it.type == "Lcom/bytedance/lobby/google/GoogleOneTapAuth;" }) {
            googleOneTapAuthAvailableMethod.returnEarly(true)
        }

        googleAuthSignInMethod.apply {
            val createIntentIndex = indexOfFirstInstructionOrThrow {
                getReference<MethodReference>()?.returnType == "Landroid/content/Intent;"
            }
            val moveResultIndex = indexOfFirstInstructionOrThrow(createIntentIndex, Opcode.MOVE_RESULT_OBJECT)
            val intentRegister = getInstruction<OneRegisterInstruction>(moveResultIndex).registerA

            addInstructions(
                moveResultIndex + 1,
                """
                    invoke-static { v$intentRegister }, Lapp/revanced/extension/tiktok/login/GoogleLoginPatch;->redirectToMicroG(Landroid/content/Intent;)Landroid/content/Intent;
                    move-result-object v$intentRegister
                """,
            )
        }
    }
}
