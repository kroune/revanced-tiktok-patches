package app.revanced.patches.tiktok4813.feedfilter

import app.revanced.patcher.definingClass
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patches.tiktok4813.shared.locateMethods
import app.revanced.patches.tiktok4813.shared.requireCount
import app.revanced.patches.tiktok4813.shared.singleMethod
import app.revanced.util.getReference
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val FEED_API = "Lcom/ss/android/ugc/aweme/feed/api/FeedApi;"
private const val FEED_ITEM_LIST = "Lcom/ss/android/ugc/aweme/feed/model/FeedItemList;"
private const val FOLLOW_FEED_LIST = "Lcom/ss/android/ugc/aweme/follow/presenter/FollowFeedList;"

internal val BytecodePatchContext.feedApiServiceLIZMethod by gettingFirstMethodDeclaratively {
    name("fetchFeedList")
    definingClass("/FeedApiService;")
}

/** Both the request and post-processing methods take one request and return the main-feed model. */
internal fun BytecodePatchContext.feedApiMethods() = locateMethods { classDef, method ->
    classDef.type == FEED_API && method.returnType == FEED_ITEM_LIST &&
        method.parameterTypes.size == 1 && method.implementation != null
}.requireCount("FeedApi response methods", 2)

/**
 * The Following loader is identified by its behaviour, not its R8 class or method name.
 * The one-argument cache lookup also reads getItems, but does not log the requested "feed".
 */
internal fun BytecodePatchContext.followFeedLoaderMethod() = singleMethod("Following feed loader") { _, method ->
    AccessFlags.STATIC.isSet(method.accessFlags) && method.returnType == FOLLOW_FEED_LIST &&
        method.parameterTypes.size >= 2 && method.implementation?.instructions?.let { instructions ->
            instructions.any { it.getReference<StringReference>()?.string == "feed" } &&
                instructions.any { instruction ->
                    instruction.getReference<MethodReference>()?.let { reference ->
                        reference.definingClass == FOLLOW_FEED_LIST && reference.name == "getItems"
                    } == true
                }
        } == true
}
