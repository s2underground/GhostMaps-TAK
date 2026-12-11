package com.atakmap.android.ghostmaps.plugin.core.app;

import static com.atakmap.android.ghostmaps.plugin.core.app.GhostMapsText.f;
import static com.atakmap.android.ghostmaps.plugin.core.app.GhostMapsText.q;

import com.atakmap.android.ghostmaps.plugin.core.Catalog;
import com.atakmap.android.ghostmaps.plugin.core.FileKind;
import com.atakmap.android.ghostmaps.plugin.core.Formats;
import com.atakmap.android.ghostmaps.plugin.core.RepoEntry;
import com.atakmap.android.ghostmaps.plugin.core.Snapshot;
import com.atakmap.android.ghostmaps.plugin.core.UpdatePlanner;
import com.atakmap.android.ghostmaps.plugin.core.app.RowBuilder.Action;
import com.atakmap.android.ghostmaps.plugin.core.app.RowBuilder.Row;
import com.atakmap.android.ghostmaps.plugin.core.app.RowBuilder.Tab;
import com.atakmap.android.ghostmaps.plugin.core.port.Clock;
import com.atakmap.android.ghostmaps.plugin.core.port.Network;
import com.atakmap.android.ghostmaps.plugin.core.port.RelativeTime;
import com.atakmap.android.ghostmaps.plugin.core.screen.Button;
import com.atakmap.android.ghostmaps.plugin.core.screen.Dialog;
import com.atakmap.android.ghostmaps.plugin.core.screen.FileRow;
import com.atakmap.android.ghostmaps.plugin.core.screen.FormValues;
import com.atakmap.android.ghostmaps.plugin.core.screen.Tabs;
import com.atakmap.android.ghostmaps.plugin.core.screen.Tone;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The GhostMaps panel as plain Java: what it shows ({@link #frame()}) and
 * what every tap and dialog button does ({@link #tap}, {@link #choose}).
 * It holds only what the user is looking at (tab, folder, filter) and the
 * engine's latest {@link Snapshot}; it never reads ATAK, the disk or the
 * network. The host draws the frame, passes taps back and carries out the
 * {@link Outcome}, handing any {@link Command} to the engine.
 */
public final class GhostMapsApp {

    /** Ask before downloading anything at least this big. */
    public static final long CONFIRM_BYTES = 10L * 1024 * 1024;
    /** On cellular/hotspot, ask from this size. */
    public static final long CONFIRM_BYTES_METERED = 2L * 1024 * 1024;

    /** A tab: {@code TAB + "LATEST"}, {@code "BROWSE"} or {@code "INSTALLED"}. */
    public static final String TAB = "tab:";
    /** The refresh button. */
    public static final String REFRESH = "refresh";
    /** A long-press on the refresh button: save a troubleshooting report. */
    public static final String DIAGNOSTICS = "diagnostics";
    public static final String UPDATE_ALL = "update_all";
    /** The breadcrumb: up one folder. */
    public static final String UP = "up";
    /** The filter box's clear button. */
    public static final String CLEAR = "clear";
    /**
     * The filter box's text changed. Pass the text in the values under
     * this same id.
     */
    public static final String FILTER = "filter";

    /** Row actions are {@code VERB + ':' + row key}; tapping the row itself is TAP. */
    private static final String TAP = "TAP";

    /** Everything the panel shows at one moment. */
    public static final class Frame {
        public final Tabs tabs;
        /** True: show a spinner in place of the refresh button. */
        public final boolean refreshing;
        /** What a screen reader says for the refresh button. */
        public final String refreshDescription;
        /** The Update all button, or null when hidden. */
        public final Button updateAll;
        /** The filter box's text as the user typed it. */
        public final String filter;
        public final String filterHint;
        /** The filter box's clear button (its label is its description), or null when hidden. */
        public final Button clear;
        /** Browse: the folder shown, tapping it goes up; null when hidden. */
        public final Button breadcrumb;
        /** The status line (several lines). */
        public final String status;
        public final List<FileRow> rows;

        Frame(Tabs tabs, boolean refreshing, Button updateAll, String filter, Button clear,
                Button breadcrumb, String status, List<FileRow> rows) {
            this.tabs = tabs;
            this.refreshing = refreshing;
            this.refreshDescription = GhostMapsText.REFRESH;
            this.updateAll = updateAll;
            this.filter = filter;
            this.filterHint = GhostMapsText.FILTER_HINT;
            this.clear = clear;
            this.breadcrumb = breadcrumb;
            this.status = status;
            this.rows = Collections.unmodifiableList(new ArrayList<>(rows));
        }
    }

    /** What a dialog's positive button does once chosen. */
    private interface Step {
        Outcome run();
    }

    private final Clock clock;
    private final Network network;
    private final RelativeTime relativeTime;

    private Tab tab = Tab.LATEST;
    private String folder = "";
    private String filter = "";
    private Snapshot snapshot;
    /** The rows of the last frame, by key, for taps and menu choices. */
    private final Map<String, Row> rows = new HashMap<>();
    /** Dialogs' positive buttons by action id; the oldest are dropped. */
    private final Map<String, Step> pending = new LinkedHashMap<String, Step>() {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Step> eldest) {
            return size() > 32;
        }
    };
    private int dialogs;

    public GhostMapsApp(Clock clock, Network network, RelativeTime relativeTime) {
        this.clock = clock;
        this.network = network;
        this.relativeTime = relativeTime;
    }

    /** The engine's latest snapshot; draw {@link #frame()} after. */
    public void show(Snapshot s) {
        snapshot = s;
    }

    // ----------------------------------------------------------------- frame

    /** What to draw now, or null before the first snapshot. */
    public Frame frame() {
        Snapshot s = snapshot;
        if (s == null)
            return null;
        Catalog c = s.catalog();
        folder = RowBuilder.existingFolder(c, folder);
        String f = filter.trim();
        List<Row> built = RowBuilder.build(s, tab, folder, f);

        List<Tabs.Tab> ts = new ArrayList<>();
        ts.add(tab(Tab.LATEST, GhostMapsText.TAB_LATEST, false));
        ts.add(tab(Tab.BROWSE, GhostMapsText.TAB_BROWSE, false));
        ts.add(tab(Tab.INSTALLED, s.records.isEmpty() ? GhostMapsText.TAB_INSTALLED
                : f(GhostMapsText.TAB_INSTALLED_N, s.records.size()), s.updateCount > 0));

        Button updateAll = s.updateCount > 0 && tab != Tab.BROWSE
                ? new Button(UPDATE_ALL, GhostMapsText.UPDATE_ALL, Button.Kind.ATTENTION, 1f, true)
                : null;
        Button clear = filter.length() > 0 ? Button.of(CLEAR, GhostMapsText.CLEAR) : null;
        Button crumb = null;
        if (tab == Tab.BROWSE && f.isEmpty() && !folder.isEmpty())
            crumb = Button.of(UP, Formats.folder(folder)).withIcon("up")
                    .described(GhostMapsText.UP + ": " + Formats.folder(folder));

        rows.clear();
        List<FileRow> out = new ArrayList<>();
        for (Row r : built) {
            String key = key(r);
            if (key != null)
                rows.put(key, r);
            out.add(fileRow(r, key));
        }
        return new Frame(new Tabs(ts), s.refreshing, updateAll, filter, clear, crumb,
                statusText(s, f, built.isEmpty()), out);
    }

    private Tabs.Tab tab(Tab t, String label, boolean attention) {
        boolean on = tab == t;
        return new Tabs.Tab(TAB + t.name(), label, on, attention,
                on ? f(GhostMapsText.TAB_SELECTED, label) : label);
    }

    private String statusText(Snapshot s, String f, boolean empty) {
        StringBuilder sb = new StringBuilder();
        if (s.listing == null) {
            sb.append(s.listingError != null && !s.refreshing ? s.listingError
                    : GhostMapsText.STATUS_LOADING);
        } else if (s.listing.notice != null) {
            sb.append(f(GhostMapsText.STATUS_SAVED, ago(s.listing.checkedAt), s.listing.notice));
        } else {
            int n = s.listing.catalog.size();
            sb.append(q(n, GhostMapsText.STATUS_CHECKED_ONE, GhostMapsText.STATUS_CHECKED_OTHER, n,
                    ago(s.listing.checkedAt)));
        }
        if (s.listing != null && s.listing.truncated)
            sb.append('\n').append(GhostMapsText.STATUS_TRUNCATED);
        if (tab == Tab.INSTALLED) {
            sb.append('\n');
            if (s.records.isEmpty())
                sb.append(GhostMapsText.STATUS_NOTHING_INSTALLED);
            else if (s.updateCount > 0)
                sb.append(updates(s.updateCount));
            else if (s.listing != null)
                sb.append(GhostMapsText.STATUS_UP_TO_DATE);
        } else if (s.updateCount > 0 && tab == Tab.LATEST) {
            sb.append('\n').append(updates(s.updateCount));
        }
        if (empty && !f.isEmpty())
            sb.append('\n').append(f(GhostMapsText.STATUS_NO_MATCH, f));
        return sb.toString();
    }

    private static String updates(int n) {
        return q(n, GhostMapsText.STATUS_UPDATES_ONE, GhostMapsText.STATUS_UPDATES_OTHER, n);
    }

    /** "just now", "12 min ago", then the device's own words. */
    String ago(long t) {
        if (t <= 0)
            return "?";
        long min = (clock.now() - t) / 60000;
        if (min < 1)
            return GhostMapsText.JUST_NOW;
        if (min < 120)
            return f(GhostMapsText.MINUTES_AGO, (int) min);
        return relativeTime.ago(t);
    }

    // ------------------------------------------------------------------ rows

    /** A row's identity across frames, or null for section headers. */
    private static String key(Row r) {
        switch (r.type) {
            case UP:
                return "U";
            case FOLDER:
                return "F" + r.folder;
            case ENTRY:
                return "E" + r.entry.path();
            case RECORD:
                return "R" + r.record.record.id();
            default:
                return null;
        }
    }

    private static String act(String verb, String key) {
        return verb + ":" + key;
    }

    private FileRow fileRow(Row r, String key) {
        switch (r.type) {
            case SECTION:
                return FileRow.section(r.section == RowBuilder.Section.ICON_SETS
                        ? GhostMapsText.SECTION_ICON_SETS : GhostMapsText.SECTION_MAP_LAYERS);
            case UP: {
                String parent = r.folder.contains("/")
                        ? r.folder.substring(0, r.folder.lastIndexOf('/')) : "";
                return new FileRow(FileRow.Kind.UP, "up",
                        parent.isEmpty() ? GhostMapsText.ALL_FOLDERS : Formats.folderName(parent),
                        GhostMapsText.UP, null, null, FileRow.NO_PROGRESS, null, null,
                        Collections.<Button>emptyList(), act(TAP, key), GhostMapsText.UP);
            }
            case FOLDER: {
                String name = Formats.folderName(r.folder);
                String detail = q(r.count, GhostMapsText.FILES_COUNT_ONE,
                        GhostMapsText.FILES_COUNT_OTHER, r.count);
                return new FileRow(FileRow.Kind.FOLDER, "folder", name, detail, null, null,
                        FileRow.NO_PROGRESS, null, null, Collections.<Button>emptyList(),
                        act(TAP, key), name + ", " + detail);
            }
            default:
                break;
        }
        boolean fileName = r.type == RowBuilder.RowType.ENTRY && tab == Tab.BROWSE;
        String title = fileName ? Formats.fileName(r.entry.fileName()) : r.entry.name().getProduct();
        String detail = detailLine(r);
        String st = statusLabel(r);
        Button primary = null;
        if (r.primary != Action.NONE) {
            String label = r.primary == Action.CANCEL && !r.primaryEnabled
                    ? GhostMapsText.ACT_INSTALLING : actionLabel(r.primary, false);
            primary = button(r.primary, key, label).enabled(r.primaryEnabled)
                    .described(label + ": " + title);
        }
        Button secondary = null;
        if (r.secondary != Action.NONE) {
            String label = actionLabel(r.secondary, false);
            secondary = button(r.secondary, key, label).described(label + ": " + title);
        }
        return new FileRow(FileRow.Kind.FILE, icon(r), title, detail, st.isEmpty() ? null : st,
                tone(r.tone), r.progress, primary, secondary, menu(r, key), act(TAP, key),
                title + ". " + detail + (st.isEmpty() ? "" : ". " + st));
    }

    private static Button button(Action a, String key, String label) {
        Button b = new Button(act(a.name(), key), label,
                a == Action.UPDATE ? Button.Kind.ATTENTION : Button.Kind.NORMAL, 1f, false);
        return a == Action.REMOVE ? b.asDanger() : b;
    }

    private static List<Button> menu(Row r, String key) {
        List<Button> m = new ArrayList<>();
        for (Action a : r.menu)
            m.add(Button.of(act(a.name(), key), actionLabel(a, true)));
        return m;
    }

    private static String icon(Row r) {
        if (r.isIconSet())
            return "icon_set";
        if (r.tone == RowBuilder.Tone.ATTENTION || r.tone == RowBuilder.Tone.PROBLEM)
            return r.record != null ? "layer_update" : "layer";
        if (r.record != null && r.record.presence == Snapshot.Presence.ACTIVE)
            return "layer_installed";
        return "layer";
    }

    private static Tone tone(RowBuilder.Tone t) {
        switch (t) {
            case GOOD:
                return Tone.GREEN;
            case ATTENTION:
                return Tone.AMBER;
            case PROBLEM:
                return Tone.RED;
            default:
                return Tone.DIM;
        }
    }

    static String actionLabel(Action a, boolean inMenu) {
        switch (a) {
            case INSTALL:
                return GhostMapsText.ACT_INSTALL;
            case UPDATE:
                return GhostMapsText.ACT_UPDATE;
            case RETRY:
                return GhostMapsText.ACT_RETRY;
            case CANCEL:
                return GhostMapsText.ACT_CANCEL;
            case VIEW:
                return inMenu ? GhostMapsText.ACT_VIEW_LONG : GhostMapsText.ACT_VIEW;
            case RELOAD:
                return GhostMapsText.ACT_RELOAD;
            case ADD_ICONS:
                return GhostMapsText.ACT_ADD_ICONS;
            case REPLACE:
                return GhostMapsText.ACT_REPLACE;
            case REMOVE:
                return GhostMapsText.ACT_REMOVE;
            case FORGET:
                return GhostMapsText.ACT_FORGET;
            case DISMISS:
                return GhostMapsText.ACT_DISMISS;
            default:
                return "";
        }
    }

    static String statusLabel(Row r) {
        String arg = r.statusArg == null ? "" : r.statusArg;
        switch (r.status) {
            case ON_MAP:
                return GhostMapsText.ST_ON_MAP;
            case ICONS_INSTALLED:
                return GhostMapsText.ST_ICONS_INSTALLED;
            case LOADING:
                return GhostMapsText.ST_LOADING;
            case NOT_LOADED:
                return GhostMapsText.ST_NOT_LOADED;
            case ICONS_ADDING:
                return GhostMapsText.ST_ICONS_ADDING;
            case ICONS_NOT_ADDED:
                return GhostMapsText.ST_ICONS_NOT_ADDED;
            case REMOVING:
                return GhostMapsText.ST_REMOVING;
            case UPDATE_NEWER:
                return f(r.type == RowBuilder.RowType.RECORD ? GhostMapsText.ST_UPDATE_NEWER_TARGET
                        : GhostMapsText.ST_UPDATE_NEWER, arg);
            case UPDATE_CHANGED:
                return GhostMapsText.ST_UPDATE_CHANGED;
            case SUPERSEDED:
                return f(GhostMapsText.ST_SUPERSEDED, arg);
            case GONE:
                return r.suggestion != null ? f(GhostMapsText.ST_GONE_SUGGESTION, arg)
                        : GhostMapsText.ST_GONE;
            case UNMANAGED:
                return GhostMapsText.ST_UNMANAGED;
            case OTHER_VERSION_INSTALLED:
                return f(GhostMapsText.ST_OTHER_VERSION, arg);
            case ALSO_ELSEWHERE:
                return GhostMapsText.ST_ALSO_ELSEWHERE;
            case QUEUED:
                return GhostMapsText.ST_QUEUED;
            case DOWNLOADING:
                return f(GhostMapsText.ST_DOWNLOADING, arg);
            case INSTALLING:
                return GhostMapsText.ST_INSTALLING;
            case WAITING:
                return GhostMapsText.ST_WAITING;
            case FAILED:
                return f(GhostMapsText.ST_FAILED, arg);
            default:
                return "";
        }
    }

    private static String detailLine(Row r) {
        RepoEntry e = r.entry;
        List<String> parts = new ArrayList<>();
        if (e.kind() == FileKind.ICON_SET)
            parts.add(GhostMapsText.KIND_ICON_SET);
        String when = Formats.version(e.name());
        parts.add(when.isEmpty() ? GhostMapsText.UNDATED : when);
        parts.add(Formats.size(e.size()));
        if (r.count > 1)
            parts.add(q(r.count, GhostMapsText.DETAIL_VERSIONS_ONE,
                    GhostMapsText.DETAIL_VERSIONS_OTHER, r.count));
        if (r.showFolder)
            parts.add(Formats.folderName(e.folder()));
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isEmpty())
                continue;
            if (sb.length() > 0)
                sb.append(" \u00b7 ");
            sb.append(p);
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ taps

    /**
     * A tap on anything in the frame: a tab, the toolbar, the filter box,
     * the breadcrumb, a line, a line's button or a menu item.
     *
     * @param values the filter box's text under {@link #FILTER}, for that action
     */
    public Outcome tap(String action, FormValues values) {
        if (action == null)
            return Outcome.NOTHING;
        if (action.startsWith(TAB)) {
            Tab t;
            try {
                t = Tab.valueOf(action.substring(TAB.length()));
            } catch (IllegalArgumentException e) {
                return Outcome.NOTHING;
            }
            // tapping Browse again goes back to the top folder
            if (t == Tab.BROWSE && tab == Tab.BROWSE)
                folder = "";
            tab = t;
            return Outcome.REDRAW;
        }
        switch (action) {
            case REFRESH:
                return Outcome.command(Command.refresh());
            case DIAGNOSTICS:
                return Outcome.DIAGNOSTICS;
            case UPDATE_ALL:
                return confirmUpdateAll();
            case UP:
                goUp();
                return Outcome.REDRAW;
            case CLEAR:
                filter = "";
                return Outcome.clearFilter();
            case FILTER:
                filter = values == null ? "" : values.get(FILTER);
                return Outcome.REDRAW;
            default:
                break;
        }
        int colon = action.indexOf(':');
        if (colon < 0)
            return Outcome.NOTHING;
        Row r = rows.get(action.substring(colon + 1));
        if (r == null)
            return Outcome.NOTHING;
        String verb = action.substring(0, colon);
        if (verb.equals(TAP))
            return rowTapped(r);
        try {
            return perform(r, Action.valueOf(verb));
        } catch (IllegalArgumentException e) {
            return Outcome.NOTHING;
        }
    }

    /** A dialog button: carries out what the dialog asked about. */
    public Outcome choose(Dialog dialog, String action, FormValues values) {
        Step step = action == null ? null : pending.remove(action);
        return step == null ? Outcome.NOTHING : step.run();
    }

    private void goUp() {
        int i = folder.lastIndexOf('/');
        folder = i < 0 ? "" : folder.substring(0, i);
    }

    private Outcome rowTapped(Row r) {
        switch (r.type) {
            case UP:
                goUp();
                return Outcome.REDRAW;
            case FOLDER:
                folder = r.folder;
                return Outcome.REDRAW;
            case SECTION:
                return Outcome.NOTHING;
            default:
                break;
        }
        // tapping the row does the safe primary action; Remove has its own button and a
        // confirmation, and long-press opens the full menu
        if (r.primaryEnabled && r.primary != Action.NONE && r.primary != Action.REMOVE
                && r.primary != Action.FORGET)
            return perform(r, r.primary);
        if (!r.menu.isEmpty())
            return Outcome.menu(menu(r, key(r)));
        return Outcome.NOTHING;
    }

    private Outcome perform(final Row r, Action a) {
        String recordId = r.record != null ? r.record.record.id() : null;
        switch (a) {
            case INSTALL:
                return confirmInstall(r.entry);
            case RETRY:
                return Outcome.command(Command.install(r.job != null ? r.job.target : r.entry));
            case UPDATE: {
                final RepoEntry target = updateTarget(r);
                if (target == null)
                    return Outcome.NOTHING;
                // exactly the file the user confirmed; it replaces every installed
                // version it is the update for
                return confirmSize(target, () -> Outcome.command(Command.updateTo(target)));
            }
            case CANCEL:
            case DISMISS:
                return cancel(r);
            case VIEW:
                return r.record != null ? Outcome.flyTo(r.record.record.localPath())
                        : Outcome.NOTHING;
            case RELOAD:
            case ADD_ICONS:
                return recordId != null
                        ? Outcome.command(Command.record(Command.Kind.RELOAD, recordId))
                        : Outcome.NOTHING;
            case REPLACE:
                return confirmReplace(r);
            case REMOVE:
                return confirmRemove(r);
            case FORGET:
                return confirmForget(r);
            default:
                return Outcome.NOTHING;
        }
    }

    /** "Iran Kinetic Events (Oct 10, 2026 \u00b7 v2)", so two installed versions can't be confused. */
    private static String versionedName(RepoEntry e) {
        String v = Formats.version(e.name());
        return v.isEmpty() ? e.name().getProduct() : e.name().getProduct() + " (" + v + ")";
    }

    private static RepoEntry updateTarget(Row r) {
        if (r.type == RowBuilder.RowType.ENTRY)
            return r.entry;
        UpdatePlanner.Status st = r.record.status;
        return st != null && st.target != null ? st.target : r.entry;
    }

    // --------------------------------------------------------------- dialogs

    private Outcome ask(String title, String message, String yes, Step then, String no) {
        String id = "dialog:" + (++dialogs);
        pending.put(id, then);
        return Outcome.dialog(Dialog.builder(title).message(message).positive(yes, id)
                .negative(no).build());
    }

    private Outcome cancel(Row r) {
        final Snapshot.JobView j = r.job;
        if (j == null)
            return Outcome.NOTHING;
        if (j.phase != Snapshot.JobPhase.DOWNLOADING)
            return Outcome.command(Command.cancel(j.target.path()));
        return ask(f(GhostMapsText.DLG_STOP_TITLE, j.target.fileName()), GhostMapsText.DLG_STOP_MSG,
                GhostMapsText.DLG_STOP, () -> Outcome.command(Command.cancel(j.target.path())),
                GhostMapsText.DLG_KEEP);
    }

    private Outcome confirmInstall(final RepoEntry e) {
        Snapshot s = snapshot;
        List<String> elsewhere = s == null || e.kind() != FileKind.MAP_LAYER
                ? Collections.<String>emptyList() : s.otherSources.matching(e);
        final Step install = () -> Outcome.command(Command.install(e));
        if (elsewhere.isEmpty())
            return confirmSize(e, install);
        StringBuilder where = new StringBuilder();
        for (String p : elsewhere.subList(0, Math.min(3, elsewhere.size()))) {
            if (where.length() > 0)
                where.append('\n');
            int i = p.indexOf("/atak/");
            where.append(i >= 0 ? p.substring(i + 1) : p);
        }
        return ask(GhostMapsText.DLG_ELSEWHERE_TITLE,
                f(GhostMapsText.DLG_ELSEWHERE_MSG, e.name().getProduct(), where.toString()),
                GhostMapsText.DLG_INSTALL_ANYWAY, () -> confirmSize(e, install),
                GhostMapsText.DLG_CANCEL);
    }

    private Outcome confirmSize(RepoEntry e, Step go) {
        boolean metered = network.metered();
        long size = e.size();
        if (size < CONFIRM_BYTES && !(metered && size >= CONFIRM_BYTES_METERED))
            return go.run();
        String msg = f(GhostMapsText.DLG_BIG_MSG, e.fileName(), Formats.size(size));
        if (metered)
            msg += "\n\n" + GhostMapsText.DLG_METERED;
        return ask(f(GhostMapsText.DLG_BIG_TITLE, Formats.size(size)), msg,
                GhostMapsText.DLG_DOWNLOAD, go, GhostMapsText.DLG_CANCEL);
    }

    private Outcome confirmUpdateAll() {
        Snapshot s = snapshot;
        if (s == null)
            return Outcome.NOTHING;
        long total = 0;
        Set<String> seen = new HashSet<>();
        for (Snapshot.RecordView v : s.records)
            if (v.hasUpdate() && seen.add(v.status.target.path()))
                total += Math.max(0, v.status.target.size());
        if (seen.isEmpty())
            return Outcome.NOTHING;
        String msg = f(GhostMapsText.DLG_UPDATE_ALL_MSG, Formats.size(total));
        if (network.metered())
            msg += "\n\n" + GhostMapsText.DLG_METERED;
        return ask(q(seen.size(), GhostMapsText.DLG_UPDATE_ALL_TITLE_ONE,
                GhostMapsText.DLG_UPDATE_ALL_TITLE_OTHER, seen.size()), msg,
                GhostMapsText.DLG_DOWNLOAD, () -> Outcome.command(Command.updateAll()),
                GhostMapsText.DLG_CANCEL);
    }

    private Outcome confirmRemove(Row r) {
        if (r.record == null)
            return Outcome.NOTHING;
        final String id = r.record.record.id();
        boolean icons = r.record.record.kind() == FileKind.ICON_SET;
        return ask(f(GhostMapsText.DLG_REMOVE_TITLE, versionedName(r.record.record.asEntry())),
                icons ? GhostMapsText.DLG_REMOVE_ICONS_MSG : GhostMapsText.DLG_REMOVE_MAP_MSG,
                GhostMapsText.ACT_REMOVE,
                () -> Outcome.command(Command.record(Command.Kind.REMOVE, id)),
                GhostMapsText.DLG_CANCEL);
    }

    private Outcome confirmForget(Row r) {
        if (r.record == null)
            return Outcome.NOTHING;
        final String id = r.record.record.id();
        return ask(f(GhostMapsText.DLG_FORGET_TITLE, r.record.record.asEntry().fileName()),
                f(GhostMapsText.DLG_FORGET_MSG, r.record.record.localPath()),
                GhostMapsText.DLG_FORGET,
                () -> Outcome.command(Command.record(Command.Kind.FORGET, id)),
                GhostMapsText.DLG_CANCEL);
    }

    private Outcome confirmReplace(Row r) {
        if (r.record == null || r.suggestion == null)
            return Outcome.NOTHING;
        final String id = r.record.record.id();
        final RepoEntry suggestion = r.suggestion;
        return ask(GhostMapsText.DLG_REPLACE_TITLE,
                f(GhostMapsText.DLG_REPLACE_MSG, r.record.record.repoPath(), suggestion.fileName(),
                        Formats.folder(suggestion.folder())),
                GhostMapsText.DLG_REPLACE,
                () -> confirmSize(suggestion,
                        () -> Outcome.command(Command.replaceWith(id, suggestion))),
                GhostMapsText.DLG_CANCEL);
    }

    // --------------------------------------------------------- notifications

    /** The message when an install finishes (the rows already show the outcome). */
    public static Outcome installFinished(RepoEntry target, String error, boolean stillLoading) {
        String name = target.name().getProduct();
        String msg = error != null ? f(GhostMapsText.TOAST_FAILED, name, error)
                : stillLoading ? f(GhostMapsText.TOAST_STILL_LOADING, name)
                        : f(GhostMapsText.TOAST_INSTALLED, name);
        return Outcome.toast(msg, error != null);
    }

    /** The message after the troubleshooting report was written (or wasn't). */
    public static Outcome diagnosticsWritten(String reportPath, String error) {
        return Outcome.toast(error == null ? f(GhostMapsText.DIAG_SAVED, reportPath)
                : f(GhostMapsText.DIAG_FAILED, error), true);
    }

    // ----------------------------------------------------------------- tests

    /** Opens a tab, folder and filter directly (tests reach states taps can't). */
    void goTo(Tab t, String inFolder, String filterText) {
        tab = t;
        folder = inFolder;
        filter = filterText;
    }

    String folder() {
        return folder;
    }
}
