package com.atakmap.android.ghostmaps.plugin.core;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

/** Short reasons for errors, as the panel and notifications show them. */
public final class Failures {

    private Failures() {
    }

    /** Short user-facing reason for an I/O error. */
    public static String describe(IOException e) {
        if (e instanceof UnknownHostException)
            return "no internet connection";
        if (e instanceof SocketTimeoutException)
            return "connection timed out";
        String m = e.getMessage();
        return m == null || m.isEmpty() ? e.getClass().getSimpleName() : m;
    }
}
