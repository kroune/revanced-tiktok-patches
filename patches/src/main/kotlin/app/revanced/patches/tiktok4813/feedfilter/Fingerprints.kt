package app.revanced.patches.tiktok4813.feedfilter

import app.revanced.patcher.*
import app.revanced.patcher.patch.BytecodePatchContext
import com.android.tools.smali.dexlib2.AccessFlags

internal val BytecodePatchContext.feedApiServiceLIZMethod by gettingFirstMethodDeclaratively {
    name("fetchFeedList")
    definingClass("/FeedApiService;")
}

internal val BytecodePatchContext.feedApiMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/ss/android/ugc/aweme/feed/api/FeedApi;")
    name("LIZ")
    returnType("Lcom/ss/android/ugc/aweme/feed/model/FeedItemList;")
}

internal val BytecodePatchContext.feedApi2Method by gettingFirstMethodDeclaratively {
    definingClass("Lcom/ss/android/ugc/aweme/feed/api/FeedApi;")
    name("LIZIZ")
    returnType("Lcom/ss/android/ugc/aweme/feed/model/FeedItemList;")
}

internal val BytecodePatchContext.followFeedMethod by gettingFirstMethodDeclaratively {
    // Obfuscated defining classes change between releases (0Cvs in 48.1.3, 0MKS in 48.2.3).
    name("LIZ")
    accessFlags(AccessFlags.PUBLIC)
    returnType("Lcom/ss/android/ugc/aweme/follow/presenter/FollowFeedList;")
    custom { parameterTypes.size >= 20 }
}