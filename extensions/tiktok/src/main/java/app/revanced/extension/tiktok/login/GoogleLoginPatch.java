package app.revanced.extension.tiktok.login;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.Log;

import app.revanced.extension.shared.Utils;

@SuppressWarnings("unused")
public class GoogleLoginPatch {
    private static final String MICROG_PACKAGE = "app.revanced.android.gms";

    public static Intent redirectToMicroG(Intent intent) {
        Context context = Utils.getContext();
        if (context == null) return intent;

        Intent microGIntent = new Intent(intent);
        microGIntent.setComponent(null);
        microGIntent.setPackage(MICROG_PACKAGE);

        Bundle extras = intent.getExtras();
        if (extras != null) {
            extras.setClassLoader(GoogleLoginPatch.class.getClassLoader());
            Object config = extras.getParcelable("config");
            while (config instanceof Bundle) {
                Bundle nested = (Bundle) config;
                nested.setClassLoader(GoogleLoginPatch.class.getClassLoader());
                Log.i("RVGoogleLogin", "Nested config keys=" + nested.keySet());
                config = nested.getParcelable("config");
            }
            Log.i("RVGoogleLogin", "Sign-in config=" + (config == null ? "null" : config.getClass().getName())
                    + ", extras=" + extras.keySet());
            if (config != null) microGIntent.putExtra("config", (Parcelable) config);
        }

        if (microGIntent.resolveActivity(context.getPackageManager()) != null) {
            return microGIntent;
        }

        return intent;
    }
}
