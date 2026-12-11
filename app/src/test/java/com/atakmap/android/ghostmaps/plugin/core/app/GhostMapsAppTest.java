package com.atakmap.android.ghostmaps.plugin.core.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.atakmap.android.ghostmaps.plugin.core.Catalog;
import com.atakmap.android.ghostmaps.plugin.core.Fixtures;
import com.atakmap.android.ghostmaps.plugin.core.Listing;
import com.atakmap.android.ghostmaps.plugin.core.OtherSources;
import com.atakmap.android.ghostmaps.plugin.core.RepoEntry;
import com.atakmap.android.ghostmaps.plugin.core.Snapshot;
import com.atakmap.android.ghostmaps.plugin.core.screen.FileRow;
import com.atakmap.android.ghostmaps.plugin.core.screen.FormValues;

import org.junit.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The controller's own rules: what the host passes in and what comes back.
 * Every frame, dialog and engine call is in the UI goldens; these cover the
 * paths the goldens don't walk (tab and folder moves, the filter box,
 * the toolbar, stale taps).
 */
public class GhostMapsAppTest {

    private static final long NOW = 1793275200000L;
    private static final RepoEntry IRAN = new RepoEntry(
            "Iran/Archive/Iran_Kinetic_Events_October_10_2026_v1.kmz", Fixtures.sha("ir"), 1000);
    private static final RepoEntry BIG = new RepoEntry(
            "Ukraine/Ukraine_FLOT_October_28_2026.kmz", Fixtures.sha("ukr"), 3L * 1024 * 1024);

    private boolean metered;

    private GhostMapsApp app(Map<String, Snapshot.JobView> jobs) {
        Catalog c = Fixtures.cat(IRAN, BIG);
        Snapshot s = new Snapshot(new Listing(c, NOW - 60000, null, false), false, null,
                Collections.<Snapshot.RecordView>emptyList(), jobs, OtherSources.NONE, 0);
        GhostMapsApp app = new GhostMapsApp(() -> NOW, () -> metered, t -> "long ago");
        app.show(s);
        return app;
    }

    private static GhostMapsApp.Frame tap(GhostMapsApp app, String action) {
        Outcome o = app.tap(action, new FormValues());
        assertTrue(action + " redraws", o.redraw);
        return app.frame();
    }

    @Test
    public void nothingToDrawBeforeTheFirstSnapshot() {
        GhostMapsApp app = new GhostMapsApp(() -> NOW, () -> false, t -> "");
        assertNull(app.frame());
        assertTrue(app.tap(GhostMapsApp.UPDATE_ALL, new FormValues()).isEmpty());
    }

    @Test
    public void tabsFoldersAndTheBreadcrumb() {
        GhostMapsApp app = app(new LinkedHashMap<String, Snapshot.JobView>());
        GhostMapsApp.Frame fr = app.frame();
        assertTrue(fr.tabs.tabs.get(0).selected);
        fr = tap(app, GhostMapsApp.TAB + "BROWSE");
        assertTrue(fr.tabs.tabs.get(1).selected);
        assertNull(fr.breadcrumb);
        FileRow iran = fr.rows.get(0);
        assertEquals(FileRow.Kind.FOLDER, iran.kind);
        fr = tap(app, iran.action);
        assertEquals("Iran", app.folder());
        fr = tap(app, fr.rows.get(1).action); // Archive
        assertEquals("Iran/Archive", app.folder());
        assertEquals(GhostMapsApp.UP, fr.breadcrumb.action);
        fr = tap(app, GhostMapsApp.UP);
        assertEquals("Iran", app.folder());
        fr = tap(app, fr.rows.get(0).action); // the Up row
        assertEquals("", app.folder());
        // tapping Browse again goes back to the top; another tab keeps the folder
        tap(app, fr.rows.get(0).action);
        tap(app, GhostMapsApp.TAB + "LATEST");
        tap(app, GhostMapsApp.TAB + "BROWSE");
        assertEquals("Iran", app.folder());
        tap(app, GhostMapsApp.TAB + "BROWSE");
        assertEquals("", app.folder());
        assertTrue(app.tap(GhostMapsApp.TAB + "NOPE", new FormValues()).isEmpty());
    }

    @Test
    public void theFilterBox() {
        GhostMapsApp app = app(new LinkedHashMap<String, Snapshot.JobView>());
        tap(app, GhostMapsApp.TAB + "BROWSE");
        assertNull(app.frame().clear);
        int all = app.frame().rows.size();
        Outcome o = app.tap(GhostMapsApp.FILTER, new FormValues().put(GhostMapsApp.FILTER, " ukr "));
        assertTrue(o.redraw);
        GhostMapsApp.Frame fr = app.frame();
        assertEquals(" ukr ", fr.filter);
        assertNotNull(fr.clear);
        assertEquals(1, fr.rows.size());
        o = app.tap(GhostMapsApp.CLEAR, new FormValues());
        assertEquals("", o.filter);
        assertTrue(o.redraw);
        fr = app.frame();
        assertEquals("", fr.filter);
        assertNull(fr.clear);
        assertEquals(all, fr.rows.size());
    }

    @Test
    public void toolbar() {
        GhostMapsApp app = app(new LinkedHashMap<String, Snapshot.JobView>());
        app.frame();
        assertEquals(Command.Kind.REFRESH, app.tap(GhostMapsApp.REFRESH, new FormValues()).command.kind);
        Outcome d = app.tap(GhostMapsApp.DIAGNOSTICS, new FormValues());
        assertTrue(d.diagnostics);
        assertNull(d.command);
        // no updates: Update all is hidden and does nothing
        assertNull(app.frame().updateAll);
        assertTrue(app.tap(GhostMapsApp.UPDATE_ALL, new FormValues()).isEmpty());
    }

    @Test
    public void meteredIsAskedWhenTheButtonIsPressed() {
        GhostMapsApp app = app(new LinkedHashMap<String, Snapshot.JobView>());
        FileRow big = app.frame().rows.get(0);
        assertEquals("Ukraine FLOT", big.title);
        Outcome o = app.tap(big.primary.action, new FormValues());
        assertEquals(Command.Kind.INSTALL, o.command.kind);
        metered = true;
        o = app.tap(big.primary.action, new FormValues());
        assertNull(o.command);
        assertTrue(o.dialog.message.contains("metered"));
        Outcome go = app.choose(o.dialog, o.dialog.positiveAction, new FormValues());
        assertEquals(Command.Kind.INSTALL, go.command.kind);
        assertEquals(BIG.path(), go.command.entry.path());
        // a dialog's button works once
        assertTrue(app.choose(o.dialog, o.dialog.positiveAction, new FormValues()).isEmpty());
        assertTrue(app.choose(o.dialog, "dialog:999", new FormValues()).isEmpty());
    }

    @Test
    public void tapsOnRowsThatAreGoneDoNothing() {
        Map<String, Snapshot.JobView> jobs = new LinkedHashMap<>();
        jobs.put(BIG.path(), new Snapshot.JobView(BIG, Snapshot.JobPhase.QUEUED, 0, null, false));
        GhostMapsApp app = app(jobs);
        FileRow queued = app.frame().rows.get(0);
        assertEquals("CANCEL", queued.primary.action.substring(0, queued.primary.action.indexOf(':')));
        tap(app, GhostMapsApp.TAB + "INSTALLED");
        assertTrue(app.tap(queued.primary.action, new FormValues()).isEmpty());
        assertTrue(app.tap(queued.action, new FormValues()).isEmpty());
        assertTrue(app.tap("NOPE:x", new FormValues()).isEmpty());
        assertTrue(app.tap("nonsense", new FormValues()).isEmpty());
        assertTrue(app.tap(null, new FormValues()).isEmpty());
    }

    @Test
    public void statusTimes() {
        GhostMapsApp app = app(new LinkedHashMap<String, Snapshot.JobView>());
        assertEquals("?", app.ago(0));
        assertEquals("just now", app.ago(NOW - 59999));
        assertEquals("1 min ago", app.ago(NOW - 60000));
        assertEquals("119 min ago", app.ago(NOW - 119 * 60000L - 59999));
        assertEquals("long ago", app.ago(NOW - 120 * 60000L));
        assertFalse(app.frame().status.isEmpty());
    }
}
