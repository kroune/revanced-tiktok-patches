package app.revanced.extension.tiktok.speed;

import android.util.Log;

import app.revanced.extension.tiktok.settings.Settings;

public class PlaybackSpeedPatch {
    private static final String TAG = "RVSpeed";

    private static void trace(String message) {
        if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, message);
    }

    public static void rememberPlaybackSpeed(float newSpeed) {
        trace("remember " + newSpeed);
        Settings.REMEMBERED_SPEED.save(newSpeed);
    }

    public static float getPlaybackSpeed() {
        float speed = Settings.REMEMBERED_SPEED.get();
        trace("restore " + speed);
        return speed;
    }
}
