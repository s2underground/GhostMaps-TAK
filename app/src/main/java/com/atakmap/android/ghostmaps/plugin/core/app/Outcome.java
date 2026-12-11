package com.atakmap.android.ghostmaps.plugin.core.app;

import com.atakmap.android.ghostmaps.plugin.core.screen.Button;
import com.atakmap.android.ghostmaps.plugin.core.screen.Dialog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What the host should do after a tap, a dialog choice or an engine event.
 * Fields left unset mean "nothing to do". The host carries them out in the
 * order they are declared here.
 */
public final class Outcome {

    /** A message to show briefly, or null. */
    public final String toast;
    /** Show {@link #toast} for longer (failures, where a report was saved). */
    public final boolean toastLong;
    /** A dialog to show, or null. */
    public final Dialog dialog;
    /**
     * A menu to show by the line that was tapped (empty for none). Its
     * buttons pass their actions back to {@link GhostMapsApp#tap}.
     */
    public final List<Button> menu;
    /** Put this text in the filter box (it was cleared), or null. */
    public final String filter;
    /** Work for the engine, or null. */
    public final Command command;
    /** Fly the map to this installed file, as ATAK's Overlay Manager does; or null. */
    public final String flyTo;
    /** Write the troubleshooting report. */
    public final boolean diagnostics;
    /** Draw {@link GhostMapsApp#frame()} again. */
    public final boolean redraw;

    private Outcome(String toast, boolean toastLong, Dialog dialog, List<Button> menu,
            String filter, Command command, String flyTo, boolean diagnostics, boolean redraw) {
        this.toast = toast;
        this.toastLong = toastLong;
        this.dialog = dialog;
        this.menu = Collections.unmodifiableList(new ArrayList<>(menu));
        this.filter = filter;
        this.command = command;
        this.flyTo = flyTo;
        this.diagnostics = diagnostics;
        this.redraw = redraw;
    }

    private static final List<Button> NO_MENU = Collections.emptyList();

    static final Outcome NOTHING = new Outcome(null, false, null, NO_MENU, null, null, null,
            false, false);
    static final Outcome REDRAW = new Outcome(null, false, null, NO_MENU, null, null, null,
            false, true);
    static final Outcome DIAGNOSTICS = new Outcome(null, false, null, NO_MENU, null, null, null,
            true, false);

    static Outcome toast(String text, boolean longer) {
        return new Outcome(text, longer, null, NO_MENU, null, null, null, false, false);
    }

    static Outcome dialog(Dialog d) {
        return new Outcome(null, false, d, NO_MENU, null, null, null, false, false);
    }

    static Outcome menu(List<Button> items) {
        return new Outcome(null, false, null, items, null, null, null, false, false);
    }

    static Outcome command(Command c) {
        return new Outcome(null, false, null, NO_MENU, null, c, null, false, false);
    }

    static Outcome flyTo(String localPath) {
        return new Outcome(null, false, null, NO_MENU, null, null, localPath, false, false);
    }

    /** Empty the filter box and redraw. */
    static Outcome clearFilter() {
        return new Outcome(null, false, null, NO_MENU, "", null, null, false, true);
    }

    /** True when there is nothing to do. */
    public boolean isEmpty() {
        return toast == null && dialog == null && menu.isEmpty() && filter == null
                && command == null && flyTo == null && !diagnostics && !redraw;
    }
}
