package app.revanced.patches.tiktok4813.interaction.seekbar

import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patches.tiktok4813.shared.singleMethod
import app.revanced.util.getReference
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val AWEME = "Lcom/ss/android/ugc/aweme/feed/model/Aweme;"
private const val VIDEO_CONTROL = "Lcom/ss/android/ugc/aweme/feed/model/VideoControl;"

internal fun BytecodePatchContext.setSeekBarShowTypeMethod() = singleMethod("seek-bar show-type setter") { _, method ->
    method.parameterTypes.lastOrNull()?.toString() == "I" &&
        method.implementation?.instructions?.any {
            it.getReference<StringReference>()?.string == "seekbar show type change, change to:"
        } == true
}

/** The feed's actual progress-bar predicate, anchored by the server-controlled field it reads. */
internal fun BytecodePatchContext.shouldShowSeekBarMethod() = singleMethod("video progress-bar predicate") { _, method ->
    AccessFlags.STATIC.isSet(method.accessFlags) && method.returnType == "Z" &&
        method.parameterTypes.map(CharSequence::toString) == listOf(AWEME) &&
        method.implementation?.instructions?.any { instruction ->
            instruction.opcode == Opcode.IGET &&
                instruction.getReference<FieldReference>()?.let { field ->
                    field.definingClass == VIDEO_CONTROL && field.name == "showProgressBar"
                } == true
        } == true
}
