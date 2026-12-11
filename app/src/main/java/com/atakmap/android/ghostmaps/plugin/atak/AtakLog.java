package com.atakmap.android.ghostmaps.plugin.atak;

import com.atakmap.android.ghostmaps.plugin.core.port.Log;

/** The core's log lines, in ATAK's log under one tag. */
public final class AtakLog implements Log {

    private final String tag;

    public AtakLog(String tag) {
        this.tag = tag;
    }

    @Override
    public void i(String msg) {
        com.atakmap.coremap.log.Log.i(tag, msg);
    }

    @Override
    public void w(String msg, Throwable t) {
        com.atakmap.coremap.log.Log.w(tag, msg, t);
    }
}
