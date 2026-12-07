package app.revanced.extension.tiktok.settings;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.preference.PreferenceFragment;
import android.util.TypedValue;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import app.revanced.extension.tiktok.settings.preference.TikTokPreferenceFragment;

import com.bytedance.ies.ugc.aweme.commercialize.compliance.personalization.AdPersonalizationActivity;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

/**
 * Hooks AdPersonalizationActivity to inject a custom {@link TikTokPreferenceFragment}.
 */
@SuppressWarnings({"deprecation", "unused"})
public class TikTokActivityHook {
    public static Object createSettingsEntry(String entryClazzName, String entryInfoClazzName) {
        try {
            Class<?> entryClazz = Class.forName(entryClazzName);
            Class<?> entryInfoClazz = Class.forName(entryInfoClazzName);
            Constructor<?> entryConstructor = entryClazz.getConstructor(entryInfoClazz);
            Constructor<?> entryInfoConstructor = entryInfoClazz.getDeclaredConstructors()[0];
            Object buttonInfo = entryInfoConstructor.newInstance(
                    "ReVanced settings", null, (View.OnClickListener) view -> startSettingsActivity(), "revanced");
            return entryConstructor.newInstance(buttonInfo);
        } catch (ClassNotFoundException | NoSuchMethodException | InvocationTargetException | IllegalAccessException |
                 InstantiationException e) {
            throw new RuntimeException(e);
        }
    }

    public static View wrapSettingsView(Object fragment, View content) {
        try {
            String tag = (String) fragment.getClass().getMethod("getTag").invoke(fragment);
            if (tag == null || !tag.endsWith("-ROOT")) return content;

            Context context = (Context) fragment.getClass().getMethod("getContext").invoke(fragment);
            if (context == null) return content;

            LinearLayout layout = new LinearLayout(context);
            layout.setOrientation(LinearLayout.VERTICAL);
            layout.setLayoutParams(new LinearLayout.LayoutParams(-1, -1));
            layout.setFitsSystemWindows(true);
            content.setFitsSystemWindows(false);

            TextView entry = new TextView(context);
            entry.setText("ReVanced settings");
            entry.setTextSize(16);
            int horizontal = dp(context, 20);
            entry.setPadding(horizontal, dp(context, 18), horizontal, dp(context, 18));
            TypedValue background = new TypedValue();
            context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, background, true);
            entry.setBackgroundResource(background.resourceId);
            entry.setOnClickListener(view -> {
                Intent intent = new Intent(context, AdPersonalizationActivity.class);
                intent.putExtra("revanced", true);
                context.startActivity(intent);
            });

            layout.addView(entry, new LinearLayout.LayoutParams(-1, -2));
            layout.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
            return layout;
        } catch (ReflectiveOperationException ignored) {
            return content;
        }
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    /***
     * Initialize the settings menu.
     * @param base The activity to initialize the settings menu on.
     * @return Whether the settings menu should be initialized.
     */
    public static boolean initialize(AdPersonalizationActivity base) {
        Bundle extras = base.getIntent().getExtras();
        if (extras == null || !extras.getBoolean("revanced", false)) return false;

        SettingsStatus.load();

        LinearLayout linearLayout = new LinearLayout(base);
        linearLayout.setLayoutParams(new LinearLayout.LayoutParams(-1, -1));
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        linearLayout.setFitsSystemWindows(true);
        linearLayout.setTransitionGroup(true);

        FrameLayout fragment = new FrameLayout(base);
        fragment.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        int fragmentId = View.generateViewId();
        fragment.setId(fragmentId);

        linearLayout.addView(fragment);
        base.setContentView(linearLayout);

        PreferenceFragment preferenceFragment = new TikTokPreferenceFragment();
        base.getFragmentManager().beginTransaction().replace(fragmentId, preferenceFragment).commit();

        return true;
    }

    private static void startSettingsActivity() {
        Context appContext = Utils.getContext();
        if (appContext != null) {
            Intent intent = new Intent(appContext, AdPersonalizationActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.putExtra("revanced", true);
            appContext.startActivity(intent);
        } else {
            Logger.printDebug(() -> "Utils.getContext() return null");
        }
    }
}
