package com.atakmap.android.ghostmaps.plugin.atak;

import com.atakmap.android.ghostmaps.plugin.core.port.Clock;

/** The device's wall clock, for the core (which never reads the clock itself). */
public final class DeviceClock implements Clock {

    public static final DeviceClock INSTANCE = new DeviceClock();

    private DeviceClock() {
    }

    @Override
    public long now() {
        return System.currentTimeMillis();
    }
}
