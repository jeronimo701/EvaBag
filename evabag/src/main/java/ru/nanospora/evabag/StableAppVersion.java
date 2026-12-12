package ru.nanospora.evabag;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative version ordering for a stable release and an installed Android version name. */
final class StableAppVersion {
    private static final String NUMBER = "(0|[1-9][0-9]*)";
    private static final String CORE = "v?" + NUMBER + "\\." + NUMBER + "\\." + NUMBER;
    private static final String PRERELEASE_ID = "(?:0|[1-9][0-9]*|[0-9]*[A-Za-z-][0-9A-Za-z-]*)";
    private static final String BUILD_ID = "[0-9A-Za-z-]+";
    private static final Pattern STABLE = Pattern.compile(CORE);
    private static final Pattern INSTALLED = Pattern.compile(CORE
            + "(?:-(" + PRERELEASE_ID + "(?:\\." + PRERELEASE_ID + ")*))?"
            + "(?:\\+" + BUILD_ID + "(?:\\." + BUILD_ID + ")*)?");

    private StableAppVersion() {}

    static boolean isStableTag(String versionTag) {
        return versionTag != null && STABLE.matcher(versionTag).matches();
    }

    static boolean hasUpdate(String installedVersion, String stableTag) {
        return installedToStable(installedVersion, stableTag) < 0;
    }

    static boolean installedIsNewer(String installedVersion, String stableTag) {
        return installedToStable(installedVersion, stableTag) > 0;
    }

    private static int installedToStable(String installedVersion, String stableTag) {
        // Unknown naming is neither an update nor a downgrade; verify versionCode at install time.
        if (installedVersion == null || stableTag == null) return 0;
        Matcher installed = INSTALLED.matcher(installedVersion);
        Matcher available = STABLE.matcher(stableTag);
        if (!installed.matches() || !available.matches()) return 0;
        for (int i = 1; i <= 3; i++) {
            String current = installed.group(i);
            String latest = available.group(i);
            int order = Integer.compare(current.length(), latest.length());
            if (order == 0) order = current.compareTo(latest);
            if (order != 0) return order;
        }
        // Ignore build metadata; a stable release outranks a prerelease at the same core.
        return installed.group(4) == null ? 0 : -1;
    }
}
