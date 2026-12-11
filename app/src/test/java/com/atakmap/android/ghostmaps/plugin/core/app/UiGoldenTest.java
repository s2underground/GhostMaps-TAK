package com.atakmap.android.ghostmaps.plugin.core.app;

import com.atakmap.android.ghostmaps.plugin.core.Catalog;
import com.atakmap.android.ghostmaps.plugin.core.FileKind;
import com.atakmap.android.ghostmaps.plugin.core.Fixtures;
import com.atakmap.android.ghostmaps.plugin.core.Golden;
import com.atakmap.android.ghostmaps.plugin.core.InstallRecord;
import com.atakmap.android.ghostmaps.plugin.core.Listing;
import com.atakmap.android.ghostmaps.plugin.core.OtherSources;
import com.atakmap.android.ghostmaps.plugin.core.RepoEntry;
import com.atakmap.android.ghostmaps.plugin.core.Snapshot;
import com.atakmap.android.ghostmaps.plugin.core.UpdatePlanner;
import com.atakmap.android.ghostmaps.plugin.core.app.RowBuilder.Tab;
import com.atakmap.android.ghostmaps.plugin.core.screen.FileRow;
import com.atakmap.android.ghostmaps.plugin.net.RepoSource;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Golden files for the panel: header, status line, every row's text,
 * colour, icon, buttons and menu, and every dialog and engine call behind
 * them, for the real Oct 29 repository and for hand-made snapshots that
 * reach every state. Written in core refactor step 1 from the old pane;
 * since step 4 the same files come from {@link GhostMapsApp} through a text
 * host ({@link FrameText}), unchanged.
 */
public class UiGoldenTest {

    /** Oct 29, 2026 12:00 UTC: "now" for every "checked … ago". */
    private static final long NOW = 1793275200000L;
    private static final String DIR = "/storage/emulated/0/atak/GhostMaps/";

    /** Builds snapshots the way the engine does. */
    private static final class S {
        Catalog catalog;
        long checkedAt = NOW - 5 * 60000;
        String notice;
        boolean truncated;
        boolean refreshing;
        String listingError;
        final List<InstallRecord> records = new ArrayList<>();
        final Map<InstallRecord, Snapshot.Presence> presence = new LinkedHashMap<>();
        final Map<String, Snapshot.JobView> jobs = new LinkedHashMap<>();
        OtherSources others = OtherSources.NONE;

        S(Catalog c) {
            catalog = c;
        }

        InstallRecord add(String id, RepoEntry e, Snapshot.Presence p) {
            boolean legacy = p == Snapshot.Presence.UNMANAGED;
            InstallRecord r = new InstallRecord(id, e.path(), e.sha(), e.size(), e.kind(),
                    (legacy ? "/storage/emulated/0/atak/overlays/" : DIR) + e.fileName(),
                    e.kind() == FileKind.ICON_SET ? "uid-" + id : null,
                    legacy ? InstallRecord.Origin.LEGACY : InstallRecord.Origin.GHOSTMAPS,
                    InstallRecord.State.ACTIVE, 1, 1, null);
            records.add(r);
            presence.put(r, p);
            return r;
        }

        S job(RepoEntry e, Snapshot.JobPhase phase, int pct, String err, boolean update) {
            jobs.put(e.path(), new Snapshot.JobView(e, phase, pct, err, update));
            return this;
        }

        Snapshot snap() {
            Set<String> shas = new HashSet<>();
            for (InstallRecord r : records)
                if (r.isManaged())
                    shas.add(r.sha());
            List<Snapshot.RecordView> views = new ArrayList<>();
            List<UpdatePlanner.Status> st = new ArrayList<>();
            for (InstallRecord r : records) {
                UpdatePlanner.Status s = catalog == null ? null : UpdatePlanner.evaluate(r, catalog, shas);
                if (s != null)
                    st.add(s);
                views.add(new Snapshot.RecordView(r, presence.get(r), s));
            }
            Listing l = catalog == null ? null
                    : new Listing(catalog, checkedAt, notice, truncated);
            return new Snapshot(l, refreshing, listingError, views, jobs, others, UpdatePlanner.countUpdates(st));
        }
    }

    private static FrameText pane() throws Exception {
        return new FrameText(FrameText.Colors.load(), NOW);
    }

    // ------------------------------------------------------------ real data

    @Test
    public void realRepository() throws Exception {
        Golden.check("ui/real-2026-10-29.txt", () -> {
            FrameText p = pane();
            Catalog morning = Fixtures.real(Fixtures.MORNING_OCT_28);
            S s = new S(Fixtures.real(Fixtures.MORNING_OCT_29));
            Snapshot.Presence[] cycle = { Snapshot.Presence.ACTIVE, Snapshot.Presence.ACTIVE,
                    Snapshot.Presence.NOT_LOADED, Snapshot.Presence.LOADING };
            int i = 0;
            for (RepoEntry e : morning.latest("")) {
                if (i % 3 == 0)
                    s.add("L" + (i / 3 + 1), e, cycle[(i / 3) % cycle.length]);
                i++;
            }
            s.others = new OtherSources(Arrays.asList(
                    "/storage/emulated/0/atak/overlays/Lebanon_FLOT_October_1_2026.kmz",
                    "/storage/emulated/0/Download/datasync/China_PLA_Centers_of_Gravity.kmz"));
            Snapshot snap = s.snap();
            StringBuilder sb = new StringBuilder();
            sb.append("# Panel with the real Oct 29 repository; the newest of every third product\n"
                    + "# of Oct 28 morning installed (some loaded, some not, some loading)\n");
            screen(sb, p, snap, Tab.LATEST, "", "");
            screen(sb, p, snap, Tab.LATEST, "", "iran");
            screen(sb, p, snap, Tab.LATEST, "", "zzz");
            browseAll(sb, p, snap, "");
            screen(sb, p, snap, Tab.BROWSE, "Some/Vanished/Folder", "");
            screen(sb, p, snap, Tab.BROWSE, "", "kinetic events");
            screen(sb, p, snap, Tab.BROWSE, "", "  Iran   archive ");
            screen(sb, p, snap, Tab.INSTALLED, "", "");
            screen(sb, p, snap, Tab.INSTALLED, "", "cip");
            sb.append("\n## Update all button\n").append(updateAll(p, snap, false)).append('\n');
            sb.append("metered: ").append(updateAll(p, snap, true)).append('\n');
            sb.append("\n## Installed tab: what each row does\n");
            actions(sb, p, snap, Tab.INSTALLED, "");
            return sb.toString();
        });
    }

    private static void browseAll(StringBuilder sb, FrameText p, Snapshot snap, String folder) {
        screen(sb, p, snap, Tab.BROWSE, folder, "");
        for (String sub : snap.catalog().subfolders(folder).keySet())
            browseAll(sb, p, snap, sub);
    }

    private static void screen(StringBuilder sb, FrameText p, Snapshot snap, Tab tab, String folder, String filter) {
        String shown = RowBuilder.existingFolder(snap.catalog(), folder);
        sb.append("\n## ").append(tab).append(" folder=\"").append(folder).append('"');
        if (!shown.equals(folder))
            sb.append(" (shown: \"").append(shown).append("\")");
        sb.append(" filter=\"").append(filter).append("\"\n");
        GhostMapsApp.Frame fr = p.app(snap, tab, folder, filter, false).frame();
        sb.append(p.header(fr));
        sb.append("rows: ").append(fr.rows.size()).append('\n');
        for (FileRow r : fr.rows)
            sb.append(p.row(r));
    }

    /** Tap, long-press and every button and menu item of every row, unmetered and metered. */
    private static void actions(StringBuilder sb, FrameText p, Snapshot snap, Tab tab, String folder) {
        List<FileRow> rows = p.app(snap, tab, folder, "", false).frame().rows;
        for (int i = 0; i < rows.size(); i++) {
            FileRow r = rows.get(i);
            String head = p.row(r);
            sb.append("\n").append(head.substring(0, head.indexOf('\n'))).append('\n');
            both(sb, "tap", p.tap(fresh(p, snap, tab, folder, false), r),
                    p.tap(fresh(p, snap, tab, folder, true), r));
            sb.append("  long-press: ").append(FrameText.longPress(r)).append('\n');
            for (Map.Entry<String, String> a : FrameText.actions(r).entrySet())
                both(sb, a.getKey(), p.press(fresh(p, snap, tab, folder, false), a.getValue()),
                        p.press(fresh(p, snap, tab, folder, true), a.getValue()));
        }
    }

    /** A new app on the same screen, so one action never affects the next. */
    private static GhostMapsApp fresh(FrameText p, Snapshot snap, Tab tab, String folder, boolean metered) {
        GhostMapsApp app = p.app(snap, tab, folder, "", metered);
        app.frame();
        return app;
    }

    private static String updateAll(FrameText p, Snapshot snap, boolean metered) {
        return p.updateAll(p.app(snap, Tab.LATEST, "", "", metered));
    }

    private static void both(StringBuilder sb, String what, String unmetered, String metered) {
        sb.append("  ").append(what).append(": ").append(indent(unmetered)).append('\n');
        if (!metered.equals(unmetered))
            sb.append("  ").append(what).append(" (metered): ").append(indent(metered)).append('\n');
    }

    private static String indent(String s) {
        return s.replace("\n", "\n    ");
    }

    // ------------------------------------------------------- every state

    private static RepoEntry e(String path, String label, long size) {
        return new RepoEntry(path, Fixtures.sha(label), size);
    }

    private static final long MB = 1024L * 1024;

    // a catalog where every row state can be reached
    private static final RepoEntry IRAN_10 = e("Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "ir10", 3 * MB);
    private static final RepoEntry IRAN_12 = e("Iran/Iran_Kinetic_Events_October_12_2026_v1.kmz", "ir12", 12 * MB);
    private static final RepoEntry IRAN_OLD = e("Iran/Archive/Iran_Kinetic_Events_October_1_2026_v1.kmz", "ir01", MB);
    private static final RepoEntry CIP_30 = e("CIP/Kinetic_Activities_Last_30_Days.kmz", "cip-new", 40 * MB);
    private static final RepoEntry LITANI = e("Lebanon/Litani_River_August_1_2026.kmz", "lit", 900 * 1024);
    private static final RepoEntry FLOT = e("Lebanon/Lebanon_FLOT_October_20_2026.kmz", "flot", 5 * MB);
    private static final RepoEntry ICONS = e("Reference/S2U Map Icons.zip", "icons", 2 * MB);
    private static final RepoEntry ICONS_B = e("Reference/Ships.zip", "ships", 300 * 1024);
    private static final RepoEntry ICONS_C = e("Reference/Aircraft Icons.zip", "air", 100 * 1024);
    private static final RepoEntry SUDAN = e("Sudan/Sudan_Frontline_October_25_2026.kml", "sud", 20 * 1024);
    private static final RepoEntry YEMEN = e("Yemen/Yemen_FLOT_October_15_2026.kmz", "yem", 11 * MB);
    private static final RepoEntry HAITI = e("Haiti/Haiti_Gangs.kmz", "hai", 1500 * 1024);
    private static final RepoEntry HAITI_SIMILAR = e("Caribbean/Haiti/Haiti_Gangs.kmz", "hai2", 2 * MB);
    private static final RepoEntry GAZA = e("Gaza/Gaza_Aid_Routes_October_27_2026.kmz", "gaza", 3 * MB);
    private static final RepoEntry UKR = e("Ukraine/Ukraine_FLOT_October_28_2026.kmz", "ukr", 7 * MB);
    private static final RepoEntry SYRIA = e("Syria/Syria_Control_October_26_2026.kmz", "syr", 64 * 1024);
    private static final RepoEntry ARMENIA = e("Caucasus/Armenia_Border_October_22_2026.kmz", "arm", 2500 * 1024);
    private static final RepoEntry ODD = e("Undated Stuff/Some Layer.kmz", "odd", 0);
    private static final RepoEntry WILD = e("US/Wildfires/Wildfires_October_29_2026.kmz", "wild", 15 * MB);
    private static final RepoEntry KURD_SIMILAR = e("Iraq/Kurdistan_Map.kmz", "kur", 22 * MB);
    private static final RepoEntry BORDER_1 = e("Border/Border_Crossings_October_1_2026.kmz", "bc1", MB);
    private static final RepoEntry BORDER_20 = e("Border/Border_Crossings_October_20_2026.kmz", "bc20", MB);
    private static final RepoEntry BORDER_OLD = e("Border/Archive/Border_Crossings_September_1_2026.kmz", "bc0", MB);
    private static final RepoEntry VEHICLES = e("Reference/Vehicles.zip", "veh-new", 4 * MB);
    private static final RepoEntry SOMALIA = e("Somalia/Somalia_Al_Shabaab_October_5_2026.kmz", "som", 25 * MB);

    // installed but different from the listing
    private static final RepoEntry CIP_OLD = e(CIP_30.path(), "cip-old", 39 * MB);
    private static final RepoEntry HAITI_GONE = e("Haiti/Haiti_Gangs.kmz", "hai0", 1200 * 1024);
    private static final RepoEntry KURD_GONE = e("Kurdistan/Kurdistan_Map.kmz", "kur0", 20 * MB);
    private static final RepoEntry VEHICLES_OLD = e(VEHICLES.path(), "veh-old", 4 * MB);
    private static final RepoEntry NO_SUCCESSOR = e("Venezuela/Venezuela_Strikes_September_3_2026.kmz", "ven", MB);
    private static final RepoEntry ICONS_GONE = e("Reference/Old Icons.zip", "oldicons", 50 * 1024);

    private static Catalog everyStateCatalog() {
        return Fixtures.cat(IRAN_10, IRAN_12, IRAN_OLD, CIP_30, LITANI, FLOT, ICONS, ICONS_B, ICONS_C, SUDAN,
                YEMEN, HAITI_SIMILAR, GAZA, UKR, SYRIA, ARMENIA, ODD, WILD, KURD_SIMILAR, BORDER_1, BORDER_20,
                BORDER_OLD, VEHICLES, SOMALIA);
    }

    private static Snapshot everyState() {
        S s = new S(everyStateCatalog());
        s.add("old-iran", IRAN_10, Snapshot.Presence.ACTIVE); // newer version available
        s.add("cip", CIP_OLD, Snapshot.Presence.ACTIVE); // changed in place
        s.add("litani", LITANI, Snapshot.Presence.ACTIVE); // on the map
        s.add("icons", ICONS, Snapshot.Presence.ACTIVE); // icons installed
        s.add("ships", ICONS_B, Snapshot.Presence.NOT_LOADED); // icons not added
        s.add("air", ICONS_C, Snapshot.Presence.LOADING); // icons adding
        s.add("sudan", SUDAN, Snapshot.Presence.NOT_LOADED); // not on the map
        s.add("syria", SYRIA, Snapshot.Presence.LOADING); // loading
        s.add("armenia", ARMENIA, Snapshot.Presence.REMOVING); // removing
        s.add("haiti", HAITI_GONE, Snapshot.Presence.ACTIVE); // gone, similar file
        s.add("venezuela", NO_SUCCESSOR, Snapshot.Presence.NOT_LOADED); // gone, nothing similar
        s.add("oldicons", ICONS_GONE, Snapshot.Presence.ACTIVE); // icon set gone
        s.add("legacy", ODD, Snapshot.Presence.UNMANAGED); // early test build
        s.add("iran-old", IRAN_OLD, Snapshot.Presence.ACTIVE); // archived older version: same update
        s.add("kurdistan", KURD_GONE, Snapshot.Presence.ACTIVE); // gone, similar file, nothing running
        s.add("border-1", BORDER_1, Snapshot.Presence.ACTIVE); // superseded
        s.add("border-20", BORDER_20, Snapshot.Presence.ACTIVE); // the newer one
        s.add("vehicles", VEHICLES_OLD, Snapshot.Presence.ACTIVE); // icon set changed, update failed
        s.job(VEHICLES, Snapshot.JobPhase.FAILED, 0, "the download didn't match GitHub's checksum", true);
        s.job(GAZA, Snapshot.JobPhase.QUEUED, 0, null, false);
        s.job(UKR, Snapshot.JobPhase.DOWNLOADING, 42, null, false);
        s.job(WILD, Snapshot.JobPhase.INSTALLING, 100, null, false);
        s.job(YEMEN, Snapshot.JobPhase.WAITING, 100, null, false);
        s.job(FLOT, Snapshot.JobPhase.FAILED, 0, "GitHub said 500 (server error)", false);
        s.job(HAITI_SIMILAR, Snapshot.JobPhase.DOWNLOADING, 7, null, false); // replacement running
        s.others = new OtherSources(Arrays.asList("/storage/emulated/0/atak/overlays/Yemen_FLOT_October_1_2026.kmz",
                "/storage/emulated/0/atak/import/Litani_River.kmz",
                "/storage/emulated/0/Download/Gaza_Aid_Routes.kml",
                "/storage/emulated/0/atak/overlays/Gaza_Aid_Routes_October_2_2026.kmz",
                "/storage/emulated/0/atak/overlays/datasync/Gaza Aid Routes September 1 2026.kmz",
                "/storage/emulated/0/atak/overlays/Gaza_Aid_Routes_old.kmz",
                "/storage/emulated/0/atak/overlays/Iran_Kinetic_Events.kmz",
                "/storage/emulated/0/atak/overlays/Somalia_Al_Shabaab_September_1_2026.kmz"));
        return s.snap();
    }

    @Test
    public void everyRowState() throws Exception {
        Golden.check("ui/every-state.txt", () -> {
            FrameText p = pane();
            Snapshot snap = everyState();
            StringBuilder sb = new StringBuilder();
            sb.append("# Hand-made snapshot reaching every row state, job phase and dialog\n");
            screen(sb, p, snap, Tab.LATEST, "", "");
            screen(sb, p, snap, Tab.BROWSE, "", "");
            screen(sb, p, snap, Tab.BROWSE, "Iran", "");
            screen(sb, p, snap, Tab.BROWSE, "Iran/Archive", "");
            screen(sb, p, snap, Tab.BROWSE, "Reference", "");
            screen(sb, p, snap, Tab.BROWSE, "Border", "");
            screen(sb, p, snap, Tab.BROWSE, "Border/Archive", "");
            screen(sb, p, snap, Tab.BROWSE, "", "haiti");
            screen(sb, p, snap, Tab.INSTALLED, "", "");
            screen(sb, p, snap, Tab.INSTALLED, "", "icons");
            sb.append("\n## Update all button\n").append(updateAll(p, snap, false)).append('\n');
            sb.append("metered: ").append(updateAll(p, snap, true)).append('\n');
            sb.append("\n## Latest tab: what each row does\n");
            actions(sb, p, snap, Tab.LATEST, "");
            sb.append("\n## Browse tab: what each row does\n");
            actions(sb, p, snap, Tab.BROWSE, "");
            actions(sb, p, snap, Tab.BROWSE, "Iran");
            actions(sb, p, snap, Tab.BROWSE, "Reference");
            actions(sb, p, snap, Tab.BROWSE, "Border/Archive");
            sb.append("\n## Installed tab: what each row does\n");
            actions(sb, p, snap, Tab.INSTALLED, "");
            return sb.toString();
        });
    }

    // -------------------------------------------------------- notifications

    @Test
    public void notifications() throws Exception {
        Golden.check("ui/notifications.txt", () -> {
            FrameText p = pane();
            StringBuilder sb = new StringBuilder("# Toasts raised by the plugin\n");
            for (RepoEntry e : new RepoEntry[] { IRAN_12, ICONS, ODD, CIP_30 }) {
                sb.append('\n').append(e.path()).append('\n');
                sb.append("  installed: ").append(FrameText.installToast(e, null, false)).append('\n');
                sb.append("  still loading: ").append(FrameText.installToast(e, null, true)).append('\n');
                sb.append("  failed: ").append(FrameText.installToast(e,
                        "GitHub answered HTTP 500; tap Retry to continue", false)).append('\n');
            }
            sb.append("\ntroubleshooting report saved: ")
                    .append(FrameText.diagnosticsToast("/storage/emulated/0/atak/tools/ghostmaps/diagnostics.txt", null))
                    .append('\n');
            sb.append("troubleshooting report failed: ").append(FrameText.diagnosticsToast(null, "No space left on device"))
                    .append('\n');
            return sb.toString();
        });
    }

    // ---------------------------------------------------------- status line

    @Test
    public void statusLine() throws Exception {
        Golden.check("ui/status-line.txt", () -> {
            FrameText p = pane();
            StringBuilder sb = new StringBuilder();
            sb.append("# Header and status line in every listing state\n");

            S first = new S(null);
            status(sb, p, "first start, loading", first.snap());
            first.listingError = "No connection to GitHub. Connect to the internet and tap refresh.";
            status(sb, p, "first start, offline", first.snap());
            first.refreshing = true;
            status(sb, p, "first start, offline, retrying", first.snap());
            first.refreshing = false;
            first.listingError = null;
            first.add("x", LITANI, Snapshot.Presence.ACTIVE);
            status(sb, p, "no listing yet, something installed", first.snap());

            S one = new S(Fixtures.cat(LITANI));
            one.checkedAt = NOW - 20000;
            status(sb, p, "one file, checked just now", one.snap());
            one.checkedAt = 0;
            status(sb, p, "checked time unknown", one.snap());
            S mins = new S(everyStateCatalog());
            for (long ago : new long[] { 59999, 60000, 119 * 60000L + 59999, 120 * 60000L, 26 * 3600000L,
                    9 * 86400000L }) {
                mins.checkedAt = NOW - ago;
                status(sb, p, "checked " + ago + " ms ago", mins.snap());
            }
            mins.checkedAt = NOW + 60000;
            status(sb, p, "checked in the future (clock moved)", mins.snap());

            S saved = new S(everyStateCatalog());
            saved.checkedAt = NOW - 30 * 60000;
            saved.notice = "Offline";
            status(sb, p, "saved copy, offline", saved.snap());
            saved.notice = "GitHub's hourly limit reached (resets at 2:15 PM)";
            saved.truncated = true;
            saved.refreshing = true;
            status(sb, p, "saved copy, rate-limited, truncated, refreshing", saved.snap());

            S upToDate = new S(everyStateCatalog());
            upToDate.add("litani", LITANI, Snapshot.Presence.ACTIVE);
            status(sb, p, "everything up to date", upToDate.snap());
            S oneUpdate = new S(everyStateCatalog());
            oneUpdate.add("old-iran", IRAN_10, Snapshot.Presence.ACTIVE);
            status(sb, p, "one update", oneUpdate.snap());
            S twoUpdates = new S(everyStateCatalog());
            twoUpdates.add("old-iran", IRAN_10, Snapshot.Presence.ACTIVE);
            twoUpdates.add("iran-old", IRAN_OLD, Snapshot.Presence.ACTIVE);
            twoUpdates.add("cip", CIP_OLD, Snapshot.Presence.NOT_LOADED);
            Snapshot two = twoUpdates.snap();
            status(sb, p, "two updates (two old Iran versions share one download)", two);
            sb.append("update all: ").append(indent(updateAll(p, two, false))).append('\n');
            sb.append("update all (metered): ").append(indent(updateAll(p, two, true))).append('\n');
            return sb.toString();
        });
    }

    private static void status(StringBuilder sb, FrameText p, String title, Snapshot snap) {
        sb.append("\n## ").append(title).append('\n');
        for (Tab t : Tab.values()) {
            sb.append("-- ").append(t).append('\n');
            sb.append(p.header(p.app(snap, t, "", "", false).frame()));
        }
        sb.append("-- ").append(Tab.LATEST).append(" filter \"nothing matches\"\n");
        sb.append(p.header(p.app(snap, Tab.LATEST, "", "nothing matches", false).frame()));
        sb.append("-- ").append(Tab.BROWSE).append(" in \"Iran/Archive\"\n");
        sb.append(p.header(p.app(snap, Tab.BROWSE, "Iran/Archive", "", false).frame()));
    }
}
