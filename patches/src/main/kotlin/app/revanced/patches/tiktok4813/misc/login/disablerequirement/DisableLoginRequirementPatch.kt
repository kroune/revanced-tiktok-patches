package app.revanced.patches.tiktok4813.misc.login.disablerequirement

import app.revanced.patcher.patch.bytecodePatch
import app.revanced.util.returnEarly

@Suppress("unused")
val disableLoginRequirementPatch = bytecodePatch("Disable login requirement (48.1.3)") {
    compatibleWith(
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically",
    )

    dependsOn(app.revanced.patches.tiktok4813.misc.managerDexRestorePatch)

    apply {
        listOf(
            mandatoryLoginServiceMethod,
            mandatoryLoginService2Method,
        ).forEach { method -> method.returnEarly() }
    }
}
