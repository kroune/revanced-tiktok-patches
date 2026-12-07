package app.revanced.extension.tiktok.spoof.sim;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;

@SuppressWarnings("unused")
public class SpoofSimPatch {
    /**
     * Native startup calls can arrive before a Context is available. Preserve the
     * original values for those calls instead of trying to read app preferences.
     */
    private static boolean isContextNotSet(String fieldSpoofed) {
        if (Utils.getContext() != null) {
            return false;
        }

        Logger.printException(() -> "Context is not yet set, cannot spoof: " + fieldSpoofed, null);
        return true;
    }

    public static String getCountryIso(String value) {
        if (isContextNotSet("countryIso")) return value;

        return "us";
    }

    public static String getOperator(String value) {
        if (isContextNotSet("MCC-MNC")) return value;

        return "310160";
    }

    public static String getOperatorName(String value) {
        if (isContextNotSet("operatorName")) return value;

        return "T-Mobile";
    }
}
