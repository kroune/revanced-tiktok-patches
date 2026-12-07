package app.revanced.patches.tiktok4813.shared

import app.revanced.patcher.*
import app.revanced.patcher.patch.BytecodePatchContext
import com.android.tools.smali.dexlib2.AccessFlags

internal val BytecodePatchContext.getEnterFromMethod by gettingFirstImmutableMethodDeclaratively {
    name("e7")
    definingClass("/BaseListFragmentPanel;")
    returnType("Ljava/lang/String;")
    accessFlags(AccessFlags.PUBLIC, AccessFlags.FINAL)
    parameterTypes("Z")
}

internal val BytecodePatchContext.onRenderFirstFrameMethod by gettingFirstMethodDeclaratively {
    name("onRenderFirstFrame")
    definingClass("/BaseListFragmentPanel;")
    returnType("V")
    parameterTypes("Ljava/lang/String;")
}
