package com.atakmap.android.ghostmaps.plugin.core.screen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One line of a file list: a section header, the way up, a folder, or a
 * file with its status, progress, up to two buttons and a menu. Tapping the
 * line passes {@link #action} back (null: it does nothing); a long-press
 * shows {@link #menu}, whose buttons pass their own actions back.
 */
public final class FileRow extends Item {

    public enum Kind {
        /** A header between groups; only {@link #title} is set. Not tappable. */
        SECTION,
        /** Back to the parent folder. */
        UP,
        FOLDER,
        FILE
    }

    /** {@link #progress}: no progress bar. */
    public static final int NO_PROGRESS = -1;
    /** {@link #progress}: a spinning bar (how far is unknown). */
    public static final int INDETERMINATE = -2;

    public final Kind kind;
    /** Icon id (the host maps it to a picture), or null. */
    public final String icon;
    public final String title;
    public final String detail;
    /** The status line, or null for none. */
    public final String status;
    public final Tone statusTone;
    /** {@link #NO_PROGRESS}, {@link #INDETERMINATE} or 0–100. */
    public final int progress;
    /** The main button, or null. */
    public final Button primary;
    /** A second button (Remove), or null. */
    public final Button secondary;
    /** The long-press menu; empty for none. */
    public final List<Button> menu;
    /** What tapping the line does, or null for nothing. */
    public final String action;
    /** What a screen reader says for the whole line. */
    public final String description;

    public FileRow(Kind kind, String icon, String title, String detail, String status,
            Tone statusTone, int progress, Button primary, Button secondary, List<Button> menu,
            String action, String description) {
        super(null);
        this.kind = kind;
        this.icon = icon;
        this.title = title;
        this.detail = detail;
        this.status = status;
        this.statusTone = statusTone == null ? Tone.DIM : statusTone;
        this.progress = progress;
        this.primary = primary;
        this.secondary = secondary;
        this.menu = Collections.unmodifiableList(new ArrayList<>(menu));
        this.action = action;
        this.description = description;
    }

    public static FileRow section(String title) {
        return new FileRow(Kind.SECTION, null, title, null, null, null, NO_PROGRESS, null, null,
                Collections.<Button>emptyList(), null, title);
    }
}
