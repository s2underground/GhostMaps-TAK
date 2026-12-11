package com.atakmap.android.ghostmaps.plugin.core.port;

/**
 * "3 hours ago", "Yesterday", "Oct 27" in the device's own language and
 * style (ATAK: Android's DateUtils). The core says "just now" and
 * "N min ago" itself and asks this only for times over two hours ago.
 */
public interface RelativeTime {

    /** How long ago {@code epochMillis} was, as the device says it. */
    String ago(long epochMillis);
}
