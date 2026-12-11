package com.atakmap.android.ghostmaps.plugin.core.port;

import com.atakmap.android.ghostmaps.plugin.core.Listing;
import com.atakmap.android.ghostmaps.plugin.core.RepoEntry;

import java.io.File;
import java.io.IOException;

/**
 * Where published files come from: the repository listing and downloads.
 * {@code net.RepoClient} is the GitHub implementation, for every host that
 * runs Java (it uses only java.net).
 */
public interface Net {

    interface Progress {
        void onProgress(long bytesDone, long bytesTotal);
    }

    /** Thrown when the user cancelled a download. */
    final class CancelledException extends IOException {
        private static final long serialVersionUID = 1L;

        public CancelledException() {
            super("Cancelled");
        }
    }

    /** No listing could be obtained and none is saved; message is user-facing. */
    final class NoListingException extends IOException {
        private static final long serialVersionUID = 1L;

        public NoListingException(String msg) {
            super(msg);
        }
    }

    /** The saved listing, or null. Does disk I/O. */
    Listing cached();

    /**
     * Fetches the current listing. Falls back to the saved one (with a
     * {@link Listing#notice}) when offline or rate-limited.
     *
     * @throws NoListingException when there's nothing to show at all
     */
    Listing refresh() throws IOException;

    /**
     * Downloads {@code entry} as published in {@code commitSha} to
     * {@code dest}, resuming a partial download, verifying the git blob SHA.
     */
    void download(RepoEntry entry, String commitSha, File dest, Progress progress,
            CancelToken cancel) throws IOException;
}
