package app.revanced.patches.tiktok4813.shared

import app.revanced.patcher.*
import app.revanced.patcher.patch.BytecodePatchContext

internal val BytecodePatchContext.onRenderFirstFrameMethod by gettingFirstMethodDeclaratively {
    name("onRenderFirstFrame")
    definingClass("/BaseListFragmentPanel;")
    returnType("V")
    parameterTypes("Ljava/lang/String;")
}
