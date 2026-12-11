package com.atakmap.android.ghostmaps.plugin.core.port;

/**
 * Cancels a download promptly: besides setting a flag checked between
 * reads, it runs the downloader's stop action (ATAK and other Java hosts:
 * disconnect the open connection) so a blocked read returns at once
 * instead of waiting for the read timeout.
 */
public final class CancelToken {

    private volatile boolean cancelled;
    private Runnable stop;

    public void cancel() {
        Runnable s;
        synchronized (this) {
            cancelled = true;
            s = stop;
        }
        if (s != null)
            s.run();
    }

    public boolean isCancelled() {
        return cancelled;
    }

    /** For the downloader: how to stop the read in progress (run now if already cancelled). */
    public synchronized void attach(Runnable stopAction) {
        stop = stopAction;
        if (cancelled)
            stopAction.run();
    }

    /** For the downloader: the read is over. */
    public synchronized void detach() {
        stop = null;
    }
}
