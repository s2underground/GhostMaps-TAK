package com.atakmap.android.ghostmaps.plugin.core.app;

import com.atakmap.android.ghostmaps.plugin.core.RepoEntry;

/**
 * Work the host hands to the engine (downloads, installs, removals run in
 * the background there; the next snapshot shows how it went). Built only
 * by the core, after any confirmation the user had to give.
 */
public final class Command {

    public enum Kind {
        /** Download and install {@link #entry} (also Retry). */
        INSTALL,
        /** Install {@link #entry} in place of every installed version it updates. */
        UPDATE_TO,
        /** Install every available update. */
        UPDATE_ALL,
        /** Install {@link #entry} and remove record {@link #recordId}. */
        REPLACE_WITH,
        /** Ask ATAK to load record {@link #recordId} again. */
        RELOAD,
        /** Remove record {@link #recordId} from ATAK and delete GhostMaps' copy. */
        REMOVE,
        /** Stop tracking record {@link #recordId}; leave its file alone. */
        FORGET,
        /** Stop the job for repository path {@link #path} (or clear its failure). */
        CANCEL,
        /** Check GitHub for a new listing now. */
        REFRESH
    }

    public final Kind kind;
    /** INSTALL, UPDATE_TO, REPLACE_WITH: the repository file. */
    public final RepoEntry entry;
    /** REPLACE_WITH, RELOAD, REMOVE, FORGET: the installed record. */
    public final String recordId;
    /** CANCEL: the job's repository path. */
    public final String path;

    private Command(Kind kind, RepoEntry entry, String recordId, String path) {
        this.kind = kind;
        this.entry = entry;
        this.recordId = recordId;
        this.path = path;
    }

    static Command install(RepoEntry e) {
        return new Command(Kind.INSTALL, e, null, null);
    }

    static Command updateTo(RepoEntry e) {
        return new Command(Kind.UPDATE_TO, e, null, null);
    }

    static Command updateAll() {
        return new Command(Kind.UPDATE_ALL, null, null, null);
    }

    static Command replaceWith(String recordId, RepoEntry e) {
        return new Command(Kind.REPLACE_WITH, e, recordId, null);
    }

    static Command record(Kind kind, String recordId) {
        return new Command(kind, null, recordId, null);
    }

    static Command cancel(String path) {
        return new Command(Kind.CANCEL, null, null, path);
    }

    static Command refresh() {
        return new Command(Kind.REFRESH, null, null, null);
    }

    @Override
    public String toString() {
        switch (kind) {
            case INSTALL:
                return "install(" + entry.path() + ")";
            case UPDATE_TO:
                return "updateTo(" + entry.path() + ")";
            case UPDATE_ALL:
                return "updateAll()";
            case REPLACE_WITH:
                return "replaceWith(" + recordId + ", " + entry.path() + ")";
            case RELOAD:
                return "reload(" + recordId + ")";
            case REMOVE:
                return "remove(" + recordId + ")";
            case FORGET:
                return "forget(" + recordId + ")";
            case CANCEL:
                return "cancel(" + path + ")";
            default:
                return "refresh()";
        }
    }
}
