package app.revanced.patches.tiktok4813.feedfilter

import app.revanced.patcher.extensions.addInstruction
import app.revanced.patcher.extensions.instructions
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patches.tiktok4813.misc.extension.sharedExtensionPatch
import app.revanced.patches.tiktok4813.misc.settings.settingsPatch
import app.revanced.patches.tiktok4813.misc.settings.settingsStatusLoadMethod
import app.revanced.patches.tiktok4813.shared.mutable
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

private const val EXTENSION_CLASS_DESCRIPTOR = "Lapp/revanced/extension/tiktok/feedfilter/FeedItemsFilter;"

@Suppress("unused")
val feedFilterPatch = bytecodePatch(
    name = "Feed filter (48.1.3)",
    description = "Removes ads, livestreams, stories, image videos " +
        "and videos with a specific amount of views or likes from the feed.",
) {
    dependsOn(
        sharedExtensionPatch,
        settingsPatch,
        app.revanced.patches.tiktok4813.misc.managerDexRestorePatch,
    )

    // Keep the patch visible in Manager's patch picker; it is tested on 48.1.3.
    compatibleWith("com.zhiliaoapp.musically")

    apply {
        val feedMethods = feedApiMethods().map { match ->
            match.mutable() to "$EXTENSION_CLASS_DESCRIPTOR->filter(Lcom/ss/android/ugc/aweme/feed/model/FeedItemList;)V"
        } + listOf(
            feedApiServiceLIZMethod to "$EXTENSION_CLASS_DESCRIPTOR->filter(Lcom/ss/android/ugc/aweme/feed/model/FeedItemList;)V",
            followFeedLoaderMethod().mutable() to "$EXTENSION_CLASS_DESCRIPTOR->filter(Lcom/ss/android/ugc/aweme/follow/presenter/FollowFeedList;)V",
        )

        feedMethods.forEach { (method, filterSignature) ->
            method.instructions.filter { it.opcode == Opcode.RETURN_OBJECT }
                .sortedByDescending { it.location.index }
                .forEach { returnInstruction ->
                    val register = (returnInstruction as OneRegisterInstruction).registerA
                    method.addInstruction(
                        returnInstruction.location.index,
                        "invoke-static { v$register }, $filterSignature",
                    )
                }
        }

        settingsStatusLoadMethod.addInstruction(
            0,
            "invoke-static {}, Lapp/revanced/extension/tiktok/settings/SettingsStatus;->enableFeedFilter()V",
        )
    }
}
