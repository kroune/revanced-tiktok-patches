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
    // TikTok 48.1.3 replaced the old getFollowFeedList call path.
    definingClass("LX/0Cvs;")
    name("LIZ")
    accessFlags(AccessFlags.PUBLIC)
    returnType("Lcom/ss/android/ugc/aweme/follow/presenter/FollowFeedList;")
}