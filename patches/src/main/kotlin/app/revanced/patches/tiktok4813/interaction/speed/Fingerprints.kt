package app.revanced.patches.tiktok4813.interaction.speed

import app.revanced.patcher.*
import app.revanced.patcher.patch.BytecodePatchContext
import com.android.tools.smali.dexlib2.AccessFlags

internal val BytecodePatchContext.getSpeedMethod by gettingFirstMethodDeclaratively {
    name("onFeedSpeedSelectedEvent")
    definingClass("/BaseListFragmentPanel;")
}

internal val BytecodePatchContext.playbackSpeedAvailabilityMethod by gettingFirstMethodDeclaratively {
    name("LIZ")
    accessFlags(AccessFlags.PUBLIC, AccessFlags.STATIC)
    returnType("Z")
    parameterTypes("Lcom/ss/android/ugc/aweme/feed/model/Aweme;")
    custom {
        immutableClassDef.methods.any {
            it.name == "LIZIZ" && it.returnType == "F" &&
                it.parameterTypes.singleOrNull() == "Lcom/ss/android/ugc/aweme/feed/model/Aweme;"
        } && immutableClassDef.methods.any {
            it.name == "LIZJ" && it.returnType == "F" &&
                it.parameterTypes.singleOrNull() == "Lcom/ss/android/ugc/aweme/feed/model/Aweme;"
        }
    }
}
