package com.atakmap.android.ghostmaps.plugin.core.app;

import java.util.Locale;

/**
 * Every word the GhostMaps panel, its dialogs and its notifications show
 * (until core refactor step 4 these lived in the plugin's strings.xml; the
 * text is unchanged). Numbers are formatted the same on every device
 * (Locale.US); plurals follow English rules.
 */
public final class GhostMapsText {

    private GhostMapsText() {
    }

    // ------------------------------------------------------- tabs, toolbar

    public static final String TAB_LATEST = "Latest";
    public static final String TAB_BROWSE = "Browse";
    public static final String TAB_INSTALLED = "Installed";
    static final String TAB_INSTALLED_N = "Installed (%1$d)";
    static final String TAB_SELECTED = "%1$s, selected";
    public static final String REFRESH = "Check GitHub for new files. Long-press to save a troubleshooting report.";
    public static final String FILTER_HINT = "Filter, e.g. iran, wildfire, border";
    public static final String CLEAR = "Clear filter";
    public static final String UPDATE_ALL = "Update all";
    static final String UP = "Up one folder";
    static final String ALL_FOLDERS = "All folders";
    static final String SECTION_MAP_LAYERS = "Map layers";
    static final String SECTION_ICON_SETS = "Icon sets";

    // ---------------------------------------------------------- status line

    static final String STATUS_LOADING = "Getting the file list from GitHub\u2026";
    static final String STATUS_CHECKED_ONE = "%1$d file on GitHub \u00b7 checked %2$s";
    static final String STATUS_CHECKED_OTHER = "%1$d files on GitHub \u00b7 checked %2$s";
    static final String STATUS_SAVED = "Showing the list saved %1$s. %2$s.";
    static final String STATUS_TRUNCATED = "GitHub sent only part of the list; some files may be missing.";
    static final String STATUS_UPDATES_ONE = "%d update available.";
    static final String STATUS_UPDATES_OTHER = "%d updates available.";
    static final String STATUS_UP_TO_DATE = "Everything installed is up to date.";
    static final String STATUS_NOTHING_INSTALLED = "Nothing installed yet. Install files from Latest or Browse.";
    static final String STATUS_NO_MATCH = "No files match \"%1$s\".";
    static final String JUST_NOW = "just now";
    static final String MINUTES_AGO = "%1$d min ago";

    // ---------------------------------------------------------- row details

    static final String KIND_ICON_SET = "Icon set";
    static final String UNDATED = "undated";
    static final String DETAIL_VERSIONS_ONE = "%d version";
    static final String DETAIL_VERSIONS_OTHER = "%d versions";
    static final String FILES_COUNT_ONE = "%d file";
    static final String FILES_COUNT_OTHER = "%d files";

    // ----------------------------------------- row status (always words too)

    static final String ST_ON_MAP = "On the map";
    static final String ST_ICONS_INSTALLED = "Installed in ATAK's icon sets";
    static final String ST_LOADING = "ATAK is loading it\u2026";
    static final String ST_NOT_LOADED = "Not on the map; tap Reload";
    static final String ST_ICONS_ADDING = "Adding to ATAK's icon sets\u2026";
    static final String ST_ICONS_NOT_ADDED = "Not in ATAK's icon sets; tap Add to ATAK";
    static final String ST_REMOVING = "Removing\u2026";
    static final String ST_UPDATE_NEWER = "Newer version available (installed: %1$s)";
    static final String ST_UPDATE_NEWER_TARGET = "Update available: %1$s";
    static final String ST_UPDATE_CHANGED = "Updated on GitHub";
    static final String ST_SUPERSEDED = "Newer version %1$s is also installed; this one can be removed";
    static final String ST_GONE = "No longer on GitHub";
    static final String ST_GONE_SUGGESTION = "No longer on GitHub. Similar file: %1$s";
    static final String ST_UNMANAGED = "Installed by an earlier test build outside GhostMaps' folder; GhostMaps won't change it";
    static final String ST_OTHER_VERSION = "Another version is installed (%1$s)";
    static final String ST_ALSO_ELSEWHERE = "Already loaded from another source (e.g. DataSync)";
    static final String ST_QUEUED = "Waiting to download";
    static final String ST_DOWNLOADING = "Downloading %1$s";
    static final String ST_INSTALLING = "Installing\u2026";
    static final String ST_WAITING = "ATAK is loading it\u2026";
    static final String ST_FAILED = "Failed: %1$s";

    // -------------------------------------------------------------- actions

    static final String ACT_INSTALL = "Install";
    static final String ACT_UPDATE = "Update";
    static final String ACT_RETRY = "Retry";
    static final String ACT_CANCEL = "Stop";
    static final String ACT_VIEW = "Show";
    static final String ACT_VIEW_LONG = "Show on map";
    static final String ACT_RELOAD = "Reload";
    static final String ACT_ADD_ICONS = "Add to ATAK";
    static final String ACT_REPLACE = "Replace\u2026";
    static final String ACT_REMOVE = "Remove";
    static final String ACT_FORGET = "Forget";
    static final String ACT_DISMISS = "Dismiss";
    static final String ACT_INSTALLING = "Installing";

    // -------------------------------------------------------------- dialogs

    static final String DLG_CANCEL = "Cancel";
    static final String DLG_DOWNLOAD = "Download";
    static final String DLG_BIG_TITLE = "Download %1$s?";
    static final String DLG_BIG_MSG = "%1$s is %2$s.";
    static final String DLG_METERED = "You're on a metered connection (cellular or hotspot).";
    static final String DLG_REMOVE_TITLE = "Remove %1$s?";
    static final String DLG_REMOVE_MAP_MSG = "This takes the layer off ATAK's map and deletes GhostMaps' copy of the file. You can install it again later.";
    static final String DLG_REMOVE_ICONS_MSG = "This removes the icon set from ATAK. Markers that use its icons fall back to ATAK's default icon. You can install it again later.";
    static final String DLG_STOP_TITLE = "Stop downloading %1$s?";
    static final String DLG_STOP_MSG = "What's already downloaded is kept, so installing it again continues where it left off.";
    static final String DLG_STOP = "Stop";
    static final String DLG_KEEP = "Keep going";
    static final String DLG_UPDATE_ALL_TITLE_ONE = "Install %d update?";
    static final String DLG_UPDATE_ALL_TITLE_OTHER = "Install %d updates?";
    static final String DLG_UPDATE_ALL_MSG = "Total download: %1$s. Each older version is removed once its replacement is on the map.";
    static final String DLG_ELSEWHERE_TITLE = "Already on this device";
    static final String DLG_ELSEWHERE_MSG = "%1$s is already loaded from outside GhostMaps (for example DataSync):\n\n%2$s\n\nInstalling it here as well puts a second copy on the map. GhostMaps never changes or removes files it didn't install.";
    static final String DLG_INSTALL_ANYWAY = "Install anyway";
    static final String DLG_REPLACE_TITLE = "Replace with a similar file?";
    static final String DLG_REPLACE_MSG = "Installed: %1$s\n(no longer on GitHub)\n\nSimilar file on GitHub: %2$s\nin %3$s\n\nGhostMaps can't tell for sure that this is the same map. Install it and remove the old one?";
    static final String DLG_REPLACE = "Replace";
    static final String DLG_FORGET_TITLE = "Forget %1$s?";
    static final String DLG_FORGET_MSG = "GhostMaps stops tracking this file but leaves it where it is (%1$s). To take it off the map, remove it in ATAK's Overlay Manager.";
    static final String DLG_FORGET = "Forget";

    // -------------------------------------------------------- notifications

    static final String TOAST_INSTALLED = "GhostMaps: %1$s installed";
    static final String TOAST_STILL_LOADING = "GhostMaps: %1$s downloaded; ATAK is still loading it";
    static final String TOAST_FAILED = "GhostMaps: %1$s failed. %2$s";
    static final String DIAG_SAVED = "GhostMaps troubleshooting report saved to %1$s";
    static final String DIAG_FAILED = "Could not save the troubleshooting report: %1$s";

    // ----------------------------------------------------------- formatting

    /** {@code pattern} filled in, the same on every device. */
    static String f(String pattern, Object... args) {
        return String.format(Locale.US, pattern, args);
    }

    /** English plural: {@code one} for 1, otherwise {@code other}; then filled in. */
    static String q(int n, String one, String other, Object... args) {
        return f(n == 1 ? one : other, args);
    }
}
