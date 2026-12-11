package com.atakmap.android.ghostmaps.plugin.core.port;

/** What the core writes to the host's log (ATAK: logcat, through {@code atak.AtakLog}). */
public interface Log {

    void i(String msg);

    void w(String msg, Throwable t);

    Log NONE = new Log() {
        @Override
        public void i(String msg) {
        }

        @Override
        public void w(String msg, Throwable t) {
        }
    };
}
