package com.atakmap.android.ghostmaps.plugin.core.port;

/**
 * Time source. The core never reads the clock itself: the host passes one
 * in (the ATAK host's is {@code atak.DeviceClock}), and tests pass a fake.
 */
public interface Clock {

    long now();
}
