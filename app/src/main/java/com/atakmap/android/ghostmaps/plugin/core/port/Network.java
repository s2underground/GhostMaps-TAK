package com.atakmap.android.ghostmaps.plugin.core.port;

/** The device's network, as far as the core needs to know it. */
public interface Network {

    /**
     * True on a connection the user may pay for by the megabyte (cellular,
     * a phone's hotspot). The core asks before smaller downloads then.
     * False when unknown.
     */
    boolean metered();

    /** A network that is never metered (tests, desktops). */
    Network UNMETERED = new Network() {
        @Override
        public boolean metered() {
            return false;
        }
    };
}
