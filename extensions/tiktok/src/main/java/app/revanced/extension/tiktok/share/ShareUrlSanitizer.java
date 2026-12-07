package app.revanced.extension.tiktok.share;

import app.revanced.extension.shared.privacy.LinkSanitizer;
import app.revanced.extension.shared.settings.BaseSettings;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@SuppressWarnings("unused")
public final class ShareUrlSanitizer {

    private static final LinkSanitizer sanitizer = new LinkSanitizer();
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s<>\\\"']+");

    /**
     * Injection point for setting check.
     */
    public static boolean shouldSanitize() {
        return BaseSettings.SANITIZE_SHARING_LINKS.get();
    }

    public static String sanitizeShareText(final String text) {
        if (text == null || text.isEmpty() || !shouldSanitize()) return text;

        Matcher matcher = URL_PATTERN.matcher(text);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String sanitized = sanitizer.sanitizeURLString(matcher.group());
            matcher.appendReplacement(result, Matcher.quoteReplacement(sanitized));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    /**
     * Injection point for URL sanitization.
     */
    public static String sanitizeShareUrl(final String url) {
        if (url == null || url.isEmpty()) {
            return url;
        }

        return sanitizer.sanitizeURLString(url);
    }
}
