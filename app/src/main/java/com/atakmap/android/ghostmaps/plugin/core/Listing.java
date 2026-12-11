package com.atakmap.android.ghostmaps.plugin.core;

/** A repository listing and where it came from. Immutable. */
public final class Listing {
    public final Catalog catalog;
    /** When the source last confirmed this listing (ms since epoch). */
    public final long checkedAt;
    /** Null when fresh; otherwise why a saved copy is shown. */
    public final String notice;
    public final boolean truncated;

    public Listing(Catalog catalog, long checkedAt, String notice, boolean truncated) {
        this.catalog = catalog;
        this.checkedAt = checkedAt;
        this.notice = notice;
        this.truncated = truncated;
    }

    public Listing withNotice(String n) {
        return new Listing(catalog, checkedAt, n, truncated);
    }
}
