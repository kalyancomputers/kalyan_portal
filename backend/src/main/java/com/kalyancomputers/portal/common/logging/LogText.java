package com.kalyancomputers.portal.common.logging;

import java.util.regex.Pattern;

/** Makes text safe to write to a log file. */
public final class LogText {

    private static final Pattern LINE_BREAKS_AND_CONTROLS = Pattern.compile("[\\p{Cntrl}\\u0085\\u2028\\u2029]+");
    private static final Pattern JWT = Pattern.compile("eyJ[\\w-]+\\.[\\w-]*\\.?[\\w-]*");
    private static final Pattern BEARER = Pattern.compile("(?i)(bearer\\s+)[\\w.~+/=-]+");
    private static final Pattern NAMED_SECRET = Pattern.compile(
            "(?i)(\"?[\\w-]*(?:password|secret|token|authorization|cookie)\"?\\s*[=:]\\s*)(\"[^\"]*\"|[^\\s,;&)\\]}]+)");

    private LogText() {
    }

    /** One line, no control characters. Use for every value that came from a user. */
    public static String clean(String text) {
        return text == null ? "" : LINE_BREAKS_AND_CONTROLS.matcher(text).replaceAll(" ");
    }

    /** Safety net only: code must not pass secrets to a logger in the first place. */
    static String maskSecrets(String text) {
        String masked = JWT.matcher(text).replaceAll("***");
        masked = BEARER.matcher(masked).replaceAll("$1***");
        return NAMED_SECRET.matcher(masked).replaceAll("$1***");
    }
}
