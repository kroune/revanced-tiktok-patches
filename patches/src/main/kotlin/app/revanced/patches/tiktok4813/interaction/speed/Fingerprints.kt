package app.revanced.patches.tiktok4813.interaction.speed

import app.revanced.patcher.*
import app.revanced.patcher.patch.BytecodePatchContext
import com.android.tools.smali.dexlib2.AccessFlags

internal val BytecodePatchContext.getSpeedMethod by gettingFirstMethodDeclaratively {
    name("onFeedSpeedSelectedEvent")
    definingClass("/BaseListFragmentPanel;")
}

internal val BytecodePatchContext.playbackSpeedAvailabilityMethod by gettingFirstMethodDeclaratively {
    definingClass("LX/05zU;")
    name("LIZ")
    accessFlags(AccessFlags.PUBLIC, AccessFlags.STATIC)
    returnType("Z")
    parameterTypes("Lcom/ss/android/ugc/aweme/feed/model/Aweme;")
}
