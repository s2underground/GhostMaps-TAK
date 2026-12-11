package com.atakmap.android.ghostmaps.plugin.core.engine;

import com.atakmap.android.ghostmaps.plugin.core.FileKind;
import com.atakmap.android.ghostmaps.plugin.core.Fixtures;
import com.atakmap.android.ghostmaps.plugin.core.Golden;
import com.atakmap.android.ghostmaps.plugin.core.InstallRecord;
import com.atakmap.android.ghostmaps.plugin.core.InstallStore;
import com.atakmap.android.ghostmaps.plugin.core.RepoEntry;
import com.atakmap.android.ghostmaps.plugin.core.Snapshot;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Golden files for the engine: whole sessions with a fake ATAK and
 * repository, recording after every step what GhostMaps asked ATAK to do,
 * the notifications it raised, what the panel was given to show, the files
 * on disk and installed.json. Core refactor step 1 (tests only).
 */
public class EngineGoldenTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static final String V1 = "Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz";
    private static final String V2 = "Iran/Iran_Kinetic_Events_October_12_2026_v1.kmz";
    private static final String V3 = "Iran/Iran_Kinetic_Events_October_14_2026_v1.kmz";
    private static final String LITANI = "Lebanon/Litani_River_August_1_2026.kmz";
    private static final String ICONS = "Reference/S2U Map Icons.zip";

    /** One recorded session. */
    private static final class Rec {
        final EngineHarness h;
        final Golden.Normalizer norm;
        final StringBuilder sb;
        final long start;
        int calls;
        int finished;
        int warnings;
        String lastStore = "";

        Rec(File root, StringBuilder sb, String title) {
            this.h = new EngineHarness(root);
            this.norm = new Golden.Normalizer().path(root, "<root>");
            this.sb = sb;
            this.start = h.clock.now();
            sb.append("\n## ").append(title).append('\n');
        }

        void install(RepoEntry e) {
            h.engine.install(e);
            h.advance(Tuning.CONFIRM_POLL_MS);
        }

        void step(String what) {
            sb.append("\n### ").append(what).append(" (t=+").append(h.clock.now() - start).append(" ms)\n");
            List<String> c = h.platform.calls;
            if (c.size() > calls)
                sb.append("atak calls: ").append(c.subList(calls, c.size())).append('\n');
            calls = c.size();
            if (h.finished.size() > finished)
                sb.append("notified: ").append(norm.apply(h.finished.subList(finished, h.finished.size())
                        .toString())).append('\n');
            finished = h.finished.size();
            if (h.log.warnings.size() > warnings)
                sb.append("logged: ").append(norm.apply(h.log.warnings.subList(warnings, h.log.warnings.size())
                        .toString())).append('\n');
            warnings = h.log.warnings.size();
            sb.append("repo: downloads=").append(h.repo.downloads).append(" refreshes=").append(h.repo.refreshes)
                    .append('\n');
            if (!h.snapshots.isEmpty())
                snapshot(h.last());
            sb.append("atak: loaded=").append(names(h.platform.loaded)).append(" iconSets=")
                    .append(h.platform.iconSets).append('\n');
            sb.append("files: ").append(files()).append('\n');
            String store = h.storeFile.isFile() ? read(h.storeFile) : "(none)";
            if (!store.equals(lastStore)) {
                sb.append("installed.json:\n").append(norm.apply(store)).append('\n');
                lastStore = store;
            }
        }

        void snapshot(Snapshot s) {
            sb.append("panel: listing=")
                    .append(s.listing == null ? "none" : s.listing.catalog.size() + " files")
                    .append(s.listing != null && s.listing.notice != null ? " notice=" + s.listing.notice : "")
                    .append(s.listingError != null ? " error=" + s.listingError : "")
                    .append(s.refreshing ? " refreshing" : "").append(" updates=").append(s.updateCount)
                    .append('\n');
            for (Snapshot.RecordView v : s.records) {
                InstallRecord r = v.record;
                sb.append("  record ").append(norm.id(r.id())).append(' ').append(r.repoPath()).append(' ')
                        .append(r.state()).append(" presence=").append(v.presence);
                if (v.status != null) {
                    sb.append(" status=").append(v.status.kind);
                    if (v.status.target != null)
                        sb.append(" target=").append(v.status.target.path());
                    if (v.status.suggestion != null)
                        sb.append(" suggestion=").append(v.status.suggestion.path());
                }
                if (r.iconSetUid() != null)
                    sb.append(" uid=").append(r.iconSetUid());
                if (!r.replaces().isEmpty()) {
                    List<String> ids = new ArrayList<>();
                    for (String id : r.replaces())
                        ids.add(norm.id(id));
                    sb.append(" replaces=").append(ids);
                }
                sb.append(" file=").append(norm.apply(r.localPath())).append('\n');
            }
            for (Snapshot.JobView j : s.jobs.values())
                sb.append("  job ").append(j.target.path()).append(' ').append(j.phase).append(' ')
                        .append(j.percent).append('%').append(j.isUpdate ? " update" : "")
                        .append(j.error != null ? " error=" + norm.apply(j.error) : "").append('\n');
        }

        /** The engine's troubleshooting text (the long-press report). */
        void dump() {
            final String[] out = new String[1];
            h.engine.dumpState(new GhostMapsEngine.Callback<String>() {
                @Override
                public void accept(String text) {
                    out[0] = text;
                }
            });
            h.settle();
            sb.append("troubleshooting report:\n").append(norm.apply(out[0]));
        }

        private String names(java.util.Collection<String> paths) {
            List<String> l = new ArrayList<>();
            for (String p : paths)
                l.add(norm.apply(p));
            return l.toString();
        }

        /** Everything under atak/ (the test's own scratch files are left out). */
        private String files() {
            List<String> out = new ArrayList<>();
            walk(new File(h.root, "atak"), "atak", out);
            Collections.sort(out);
            return out.toString();
        }

        private static void walk(File dir, String rel, List<String> out) {
            File[] kids = dir.listFiles();
            if (kids == null)
                return;
            for (File f : kids) {
                String r = rel + "/" + f.getName();
                if (f.isDirectory())
                    walk(f, r, out);
                else if (f.getName().startsWith("installed.json"))
                    out.add(r); // holds absolute paths, so its length depends on the machine
                else
                    out.add(r + " (" + f.length() + ")");
            }
        }

        private static String read(File f) {
            try {
                return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            } catch (IOException e) {
                return "(unreadable: " + e.getMessage() + ")";
            }
        }
    }

    private Rec rec(StringBuilder sb, String title) throws IOException {
        return new Rec(tmp.newFolder(), sb, title);
    }

    private static byte[] zipBytes(File f) throws IOException {
        return Files.readAllBytes(f.toPath());
    }

    // ------------------------------------------------------- install, update

    @Test
    public void installAndUpdate() throws Exception {
        Golden.check("engine/install-update.txt", () -> {
            StringBuilder sb = new StringBuilder("# Engine: installing and updating\n");

            Rec r = rec(sb, "install, install twice, same file name from another folder, update");
            RepoEntry v1 = r.h.kmz(V1);
            RepoEntry lit = r.h.kmz(LITANI);
            RepoEntry a = r.h.kmz("A/Yemen FLOT.kmz");
            RepoEntry b = r.h.kmz("B/Yemen FLOT.kmz", "other");
            r.h.publish(v1, lit, a, b);
            r.h.start();
            r.step("started");
            r.h.engine.panelOpened();
            r.h.settle();
            r.step("panel opened (listing is fresh, no refresh)");
            r.h.engine.install(v1);
            r.h.engine.install(v1);
            r.h.advance(Tuning.CONFIRM_POLL_MS);
            r.step("install tapped twice");
            r.install(a);
            r.install(b);
            r.step("same file name from two folders");
            RepoEntry v2 = r.h.kmz(V2);
            r.h.publish(v2, lit, a, b);
            r.h.engine.refresh();
            r.h.settle();
            r.step("v1 deleted on GitHub, v2 published, refreshed");
            r.h.platform.autoLoad = false;
            r.h.engine.updateTo(r.h.last().catalog().find(V2));
            r.h.advance(5_000);
            r.step("update tapped; ATAK slow to load v2");
            r.h.platform.loaded.add(EngineHarness.canonical(new File(r.h.recordAt(V2).record.localPath())));
            r.h.advance(Tuning.CONFIRM_POLL_MS + Tuning.EVENT_DEBOUNCE_MS * 2);
            r.step("ATAK loaded v2");
            r.h.advance(Tuning.LISTING_STALE_MS + 1);
            r.h.engine.panelOpened();
            r.h.settle();
            r.step("panel opened after the listing went stale");
            r.dump();

            r = rec(sb, "slow import: old version kept, finished later");
            v1 = r.h.kmz(V1);
            r.h.publish(v1);
            r.h.start();
            r.install(v1);
            v2 = r.h.kmz(V2);
            r.h.publish(v1, v2);
            r.h.engine.refresh();
            r.h.settle();
            r.step("v1 installed, v2 published");
            r.h.platform.autoLoad = false;
            r.h.engine.updateTo(r.h.last().catalog().find(V2));
            r.h.advance(Tuning.confirmTimeoutMs(FileKind.MAP_LAYER, v2.size()) + 2_000);
            r.step("ATAK didn't confirm in time");
            r.h.platform.loaded.add(EngineHarness.canonical(new File(r.h.recordAt(V2).record.localPath())));
            r.h.engine.deviceChanged();
            r.h.advance(Tuning.EVENT_DEBOUNCE_MS * 3);
            r.step("ATAK finished loading later");
            r.dump();

            r = rec(sb, "update all replaces exactly the planned records");
            v1 = r.h.kmz(V1);
            v2 = r.h.kmz(V2);
            RepoEntry other = r.h.kmz(LITANI);
            r.h.publish(v1, v2, other);
            r.h.start();
            r.install(v1);
            r.install(v2);
            r.install(other);
            RepoEntry v3 = r.h.kmz(V3);
            RepoEntry litNew = r.h.kmz("Lebanon/Litani_River_October_1_2026.kmz");
            r.h.publish(v1, v3, other, litNew);
            r.h.engine.refresh();
            r.h.settle();
            r.step("two Iran versions and Litani installed; newer of both published, v2 deleted");
            r.h.engine.updateAll();
            r.h.advance(10_000);
            r.step("update all");

            r = rec(sb, "file moved on GitHub is followed without a download");
            RepoEntry e = r.h.kmz(V1);
            r.h.publish(e);
            r.h.start();
            r.install(e);
            RepoEntry moved = r.h.entry("Middle East/Archive/" + e.fileName(), r.h.repo.content.get(e.sha()));
            RepoEntry movedLive = r.h.entry("Middle East/Iran/" + e.fileName(), r.h.repo.content.get(e.sha()));
            r.h.publish(moved, movedLive);
            r.h.engine.refresh();
            r.h.settle();
            r.step("moved to Middle East/Iran (and a copy in an archive)");

            r = rec(sb, "update tapped while a plain install of the new version is loading");
            v1 = r.h.kmz(V1);
            r.h.publish(v1);
            r.h.start();
            r.install(v1);
            v2 = r.h.kmz(V2);
            r.h.publish(v1, v2);
            r.h.engine.refresh();
            r.h.settle();
            r.h.platform.autoLoad = false;
            r.h.engine.install(v2);
            r.h.advance(2_000);
            r.step("v2 installed separately, ATAK still loading");
            r.h.engine.updateTo(v2);
            r.h.settle();
            r.step("update tapped on the v1 row");
            r.h.platform.loaded.add(EngineHarness.canonical(new File(r.h.recordAt(V2).record.localPath())));
            r.h.advance(Tuning.CONFIRM_POLL_MS + Tuning.EVENT_DEBOUNCE_MS * 2);
            r.step("ATAK loaded v2");
            return sb.toString();
        });
    }

    // ------------------------------------------------------- remove, forget

    @Test
    public void removeAndForget() throws Exception {
        Golden.check("engine/remove-forget.txt", () -> {
            StringBuilder sb = new StringBuilder("# Engine: removing and forgetting\n");

            Rec r = rec(sb, "remove unloads and deletes GhostMaps' own file");
            RepoEntry e = r.h.kmz(V1);
            r.h.publish(e);
            r.h.start();
            r.install(e);
            r.step("installed");
            r.h.engine.remove(r.h.only().record.id());
            r.h.advance(Tuning.EVENT_DEBOUNCE_MS * 2);
            r.step("removed");

            r = rec(sb, "remove is retried if ATAK didn't unload");
            e = r.h.kmz(V1);
            r.h.publish(e);
            r.h.start();
            r.install(e);
            r.h.platform.ignoreRemoves = 1;
            r.h.engine.remove(r.h.only().record.id());
            r.h.advance(Tuning.EVENT_DEBOUNCE_MS * 2);
            r.step("ATAK ignored the first request");
            r.h.advance(Tuning.REMOVE_GRACE_MS + Tuning.MISSING_GRACE_MS * 2);
            r.step("retried");

            r = rec(sb, "files from early test builds are never deleted");
            File overlays = new File(r.h.root, "atak/overlays");
            if (!overlays.mkdirs())
                throw new IOException("mkdirs");
            File legacyFile = new File(overlays, "Iran.kmz");
            Files.write(legacyFile.toPath(), "x".getBytes(StandardCharsets.UTF_8));
            InstallRecord legacy = new InstallRecord(InstallStore.newId(), V1,
                    EngineHarness.blobSha(new byte[] { 1 }), 1, FileKind.MAP_LAYER, legacyFile.getAbsolutePath(),
                    null, InstallRecord.Origin.LEGACY, InstallRecord.State.ACTIVE, 1, 1, null);
            new InstallStore(r.h.storeFile, r.h.installDir, r.h.clock).put(legacy);
            r.h.platform.loaded.add(EngineHarness.canonical(legacyFile));
            r.h.publish(r.h.kmz(V2));
            r.h.start();
            r.step("started with a record from an early test build");
            r.h.engine.updateAll();
            r.h.engine.remove(legacy.id());
            r.h.advance(60_000);
            r.step("update all and remove tapped");
            r.h.engine.forget(legacy.id());
            r.h.settle();
            r.step("forgotten");
            r.dump();

            r = rec(sb, "removing the new version mid-update keeps the old one");
            RepoEntry v1 = r.h.kmz(V1);
            r.h.publish(v1);
            r.h.start();
            r.install(v1);
            RepoEntry v2 = r.h.kmz(V2);
            r.h.publish(v1, v2);
            r.h.engine.refresh();
            r.h.settle();
            r.h.platform.autoLoad = false;
            r.h.engine.updateTo(v2);
            r.h.advance(2_000);
            r.step("update running, ATAK slow");
            String freshId = r.h.recordAt(V2).record.id();
            File freshFile = new File(r.h.recordAt(V2).record.localPath());
            r.h.engine.remove(freshId);
            r.h.settle();
            r.step("remove on the new version is refused while its install runs");
            r.h.advance(Tuning.confirmTimeoutMs(FileKind.MAP_LAYER, v2.size()));
            r.h.engine.remove(freshId);
            r.h.settle();
            r.step("still loading: remove now allowed");
            r.h.platform.loaded.add(EngineHarness.canonical(freshFile));
            r.h.engine.deviceChanged();
            r.h.advance(Tuning.REMOVE_GRACE_MS + Tuning.MISSING_GRACE_MS * 2);
            r.step("ATAK loaded it anyway; removed again");
            return sb.toString();
        });
    }

    // ------------------------------------------------- changes made in ATAK

    @Test
    public void changesOutsideGhostMaps() throws Exception {
        Golden.check("engine/device.txt", () -> {
            StringBuilder sb = new StringBuilder("# Engine: changes made outside GhostMaps\n");

            Rec r = rec(sb, "layer deleted in Overlay Manager is forgotten after the grace period");
            RepoEntry e = r.h.kmz(V1);
            r.h.publish(e);
            r.h.start();
            r.install(e);
            r.h.platform.removeMapLayer(new File(r.h.only().record.localPath()));
            r.h.engine.deviceChanged();
            r.h.advance(Tuning.EVENT_DEBOUNCE_MS);
            r.step("deleted in ATAK: first look");
            r.h.advance(Tuning.MISSING_GRACE_MS + 1);
            r.step("after the grace period");

            r = rec(sb, "nothing is decided while storage is unavailable");
            e = r.h.kmz(V1);
            r.h.publish(e);
            r.h.start();
            r.install(e);
            r.h.platform.loaded.clear();
            r.h.platform.storageAvailable = false;
            if (!new File(r.h.only().record.localPath()).delete())
                throw new IOException("delete");
            r.h.engine.deviceChanged();
            r.h.advance(5 * 60_000);
            r.step("storage unmounted for five minutes");
            r.dump();

            r = rec(sb, "nothing is decided while ATAK can't be read");
            e = r.h.kmz(V1);
            r.h.publish(e);
            r.h.start();
            r.install(e);
            r.h.platform.unreadable = true;
            r.h.engine.panelOpened();
            r.h.engine.deviceChanged();
            r.h.advance(5 * 60_000);
            r.step("ATAK unreadable for five minutes");
            r.dump();

            r = rec(sb, "a lost layer is reloaded once, only after start-up and panel use");
            e = r.h.kmz(V1);
            r.h.publish(e);
            r.h.start();
            r.install(e);
            File f = new File(r.h.only().record.localPath());
            r.h.platform.autoLoad = false;
            r.h.platform.loaded.remove(EngineHarness.canonical(f));
            r.h.engine.deviceChanged();
            r.h.advance(Tuning.EVENT_DEBOUNCE_MS);
            r.step("ATAK dropped it during start-up");
            r.h.advance(Tuning.STARTUP_QUIET_MS);
            r.h.engine.deviceChanged();
            r.h.advance(Tuning.EVENT_DEBOUNCE_MS);
            r.step("after start-up, panel not used");
            r.h.engine.panelOpened();
            r.h.advance(Tuning.EVENT_DEBOUNCE_MS);
            r.step("panel opened");
            for (int i = 0; i < 5; i++) {
                r.h.engine.panelOpened();
                r.h.engine.deviceChanged();
                r.h.advance(Tuning.MISSING_GRACE_MS);
            }
            r.step("five more panel opens and ATAK events");
            r.h.engine.reload(r.h.only().record.id());
            r.h.settle();
            r.step("reload tapped");
            return sb.toString();
        });
    }

    // ------------------------------------------------------------ icon sets

    @Test
    public void iconSets() throws Exception {
        Golden.check("engine/icon-sets.txt", () -> {
            StringBuilder sb = new StringBuilder("# Engine: icon sets\n");

            Rec r = rec(sb, "icon set goes through ATAK's icon manager, then removed");
            RepoEntry icons = r.h.iconZip(ICONS, "S2U Map Icons/", "S2U Map Icons/S2 Icons/Drone.png",
                    "S2U Map Icons/S2 Icons/UAS.png");
            r.h.publish(icons);
            r.h.start();
            r.install(icons);
            r.step("installed");
            r.h.engine.remove(r.h.only().record.id());
            r.h.advance(Tuning.EVENT_DEBOUNCE_MS * 2);
            r.step("removed");

            r = rec(sb, "the same icon set from another source is left alone");
            icons = r.h.iconZip(ICONS, "a.png");
            r.h.publish(icons);
            r.h.start();
            File probe = new File(tmp.newFolder(), "same.zip");
            Files.write(probe.toPath(), r.h.repo.content.get(icons.sha()));
            r.h.platform.iconSets.add(r.h.platform.iconSetUid(probe, null));
            r.install(icons);
            r.step("install tapped");

            r = rec(sb, "a ZIP that isn't an icon set is refused");
            RepoEntry pkg = r.h.iconZip("Packages/Mission.zip", "MANIFEST/manifest.xml", "layer.kmz");
            r.h.publish(pkg);
            r.h.start();
            r.install(pkg);
            r.step("install tapped");

            r = rec(sb, "icon set deleted in ATAK is forgotten after the grace period");
            icons = r.h.iconZip(ICONS, "a.png");
            r.h.publish(icons);
            r.h.start();
            r.install(icons);
            r.h.platform.iconSets.clear();
            r.h.engine.deviceChanged();
            r.h.advance(Tuning.EVENT_DEBOUNCE_MS);
            r.step("deleted in ATAK: first look");
            r.h.advance(Tuning.MISSING_GRACE_MS + 1);
            r.step("after the grace period");

            r = rec(sb, "ATAK ignoring the declared UID is learned");
            File zip = Fixtures.zipWithXml(new File(tmp.newFolder(), "x.zip"), "<iconset uid=\"declared\"/>",
                    "a.png");
            icons = r.h.entry(ICONS, zipBytes(zip));
            r.h.publish(icons);
            r.h.start();
            r.h.platform.autoAddIcons = false;
            r.h.engine.install(icons);
            r.h.settle();
            r.step("install tapped; ATAK hasn't reported the set yet");
            String atakUid = r.h.platform.iconSetUid(zip, null);
            r.h.platform.iconSets.add(atakUid);
            r.h.engine.iconSetAdded(atakUid);
            r.h.advance(Tuning.EVENT_DEBOUNCE_MS * 2);
            r.step("ATAK reports the set under its own UID");

            r = rec(sb, "a new version with the same UID replaces the old one only once it is in");
            RepoEntry a = r.h.entry(ICONS, zipBytes(Fixtures.zipWithXml(new File(tmp.newFolder(), "a.zip"),
                    "<iconset uid=\"s2u\"/>", "a.png")));
            r.h.publish(a);
            r.h.start();
            r.install(a);
            RepoEntry b = r.h.entry(ICONS, zipBytes(Fixtures.zipWithXml(new File(tmp.newFolder(), "b.zip"),
                    "<iconset uid=\"s2u\"/>", "a.png", "b.png")));
            r.h.publish(b);
            r.h.engine.refresh();
            r.h.settle();
            r.step("changed on GitHub");
            r.h.engine.updateTo(b);
            r.h.advance(Tuning.CONFIRM_POLL_MS * 3);
            r.step("updated");

            r = rec(sb, "a different product with the same UID is refused");
            a = r.h.entry(ICONS, zipBytes(Fixtures.zipWithXml(new File(tmp.newFolder(), "a.zip"),
                    "<iconset uid=\"s2u\"/>", "a.png")));
            RepoEntry other = r.h.entry("Other/Other Icons.zip", zipBytes(Fixtures.zipWithXml(
                    new File(tmp.newFolder(), "o.zip"), "<iconset uid=\"s2u\"/>", "z.png")));
            r.h.publish(a, other);
            r.h.start();
            r.install(a);
            r.install(other);
            r.step("second set with the same UID");

            r = rec(sb, "someone else's icon set appearing mid-install is not claimed");
            icons = r.h.iconZip(ICONS, "a.png");
            r.h.publish(icons);
            r.h.start();
            r.h.platform.autoAddIcons = false;
            r.h.engine.install(icons);
            r.h.settle();
            r.h.platform.iconSets.add("users-own-set");
            r.h.engine.iconSetAdded("users-own-set");
            r.h.advance(Tuning.EVENT_DEBOUNCE_MS * 2);
            r.step("the user imported a set meanwhile");
            r.h.engine.remove(r.h.only().record.id());
            r.h.advance(Tuning.REMOVE_GRACE_MS * 2);
            r.step("GhostMaps' set removed");

            r = rec(sb, "no icon set is installed while ATAK can't be read");
            icons = r.h.iconZip(ICONS, "a.png");
            r.h.publish(icons);
            r.h.start();
            r.h.platform.unreadable = true;
            r.h.engine.install(icons);
            r.h.settle();
            r.step("install tapped");
            return sb.toString();
        });
    }

    // --------------------------------------------------- downloads that fail

    @Test
    public void failures() throws Exception {
        Golden.check("engine/failures.txt", () -> {
            StringBuilder sb = new StringBuilder("# Engine: failed downloads, cancelling, offline\n");

            Rec r = rec(sb, "failed download shows the error and can be retried");
            RepoEntry e = r.h.kmz(V1);
            r.h.publish(e);
            r.h.start();
            r.h.repo.failNextDownloads = 1;
            r.h.engine.install(e);
            r.h.settle();
            r.step("download failed");
            r.h.engine.install(e);
            r.h.advance(Tuning.CONFIRM_POLL_MS);
            r.step("retried");

            r = rec(sb, "a retried update still replaces the old version");
            RepoEntry v1 = r.h.kmz(V1);
            r.h.publish(v1);
            r.h.start();
            r.install(v1);
            RepoEntry v2 = r.h.kmz(V2);
            r.h.publish(v1, v2);
            r.h.engine.refresh();
            r.h.settle();
            r.h.repo.failNextDownloads = 1;
            r.h.engine.updateTo(r.h.last().catalog().find(V2));
            r.h.settle();
            r.step("update download failed");
            r.h.engine.install(v2);
            r.h.advance(Tuning.CONFIRM_POLL_MS + Tuning.EVENT_DEBOUNCE_MS * 2);
            r.step("retried");

            r = rec(sb, "cancel during a download leaves nothing behind");
            e = r.h.kmz(V1);
            r.h.publish(e);
            r.h.start();
            r.h.engine.install(e);
            r.h.state.runDue();
            r.step("downloading");
            r.h.engine.cancel(V1);
            r.h.state.runDue();
            r.h.settle();
            r.step("cancelled");

            r = rec(sb, "closing ATAK during a download writes nothing afterwards");
            e = r.h.kmz(V1);
            r.h.publish(e);
            r.h.start();
            r.h.engine.install(e);
            r.h.state.runDue();
            List<Runnable> inFlight = r.h.net.drain();
            r.h.engine.dispose();
            for (Runnable run : inFlight)
                run.run();
            r.h.state.drain();
            r.step("disposed while the download finished");

            r = rec(sb, "first run offline explains itself");
            r.h.start();
            r.h.engine.panelOpened();
            r.h.settle();
            r.step("panel opened with no connection and nothing saved");
            r.dump();

            r = rec(sb, "retry after the file changed on GitHub gets the current version");
            RepoEntry first = r.h.kmz("Ops/Kinetic_Activities_Last_30_Days.kmz", "monday");
            r.h.publish(first);
            r.h.start();
            r.h.repo.failNextDownloads = 1;
            r.h.engine.install(first);
            r.h.settle();
            r.step("failed on Monday's file");
            RepoEntry today = r.h.kmz(first.path(), "tuesday");
            r.h.publish(today);
            r.h.engine.refresh();
            r.h.settle();
            r.h.engine.install(r.h.last().jobFor(first.path()).target);
            r.h.advance(Tuning.CONFIRM_POLL_MS);
            r.step("retried after Tuesday's file was published");

            r = rec(sb, "install from a stale list of a deleted file explains itself");
            e = r.h.kmz(V1);
            r.h.publish(e);
            r.h.start();
            r.h.publish(r.h.kmz(V2));
            r.h.engine.refresh();
            r.h.settle();
            r.h.engine.install(e);
            r.h.settle();
            r.step("install tapped on a file that is gone");

            r = rec(sb, "something that isn't a KMZ is never handed to ATAK");
            RepoEntry lfs = r.h.entry("Big/Census.kmz",
                    "version https://git-lfs.github.com/spec/v1\noid sha256:abc\nsize 62000000\n"
                            .getBytes(StandardCharsets.UTF_8));
            r.h.publish(lfs);
            r.h.start();
            r.h.engine.install(lfs);
            r.h.settle();
            r.step("install tapped on a Git LFS pointer");
            return sb.toString();
        });
    }

    // ------------------------------------------------------------- recovery

    @Test
    public void recovery() throws Exception {
        Golden.check("engine/recovery.txt", () -> {
            StringBuilder sb = new StringBuilder("# Engine: recovering after a crash or a lost install list\n");

            Rec r = rec(sb, "crash after placing the file is finished on the next start");
            RepoEntry e = r.h.kmz(V1);
            r.h.publish(e);
            if (!r.h.installDir.mkdirs())
                throw new IOException("mkdirs");
            File placed = new File(r.h.installDir, e.fileName());
            Files.write(placed.toPath(), r.h.repo.content.get(e.sha()));
            new InstallStore(r.h.storeFile, r.h.installDir, r.h.clock).put(new InstallRecord(InstallStore.newId(),
                    e.path(), e.sha(), e.size(), e.kind(), placed.getAbsolutePath(), null,
                    InstallRecord.Origin.GHOSTMAPS, InstallRecord.State.PLACED, 1, 1, null));
            r.step("before start");
            r.h.start();
            r.step("started");
            r.h.advance(Tuning.MISSING_GRACE_MS);
            r.step("settled");

            r = rec(sb, "a lost install list is rebuilt from GhostMaps' folder");
            e = r.h.kmz(V1);
            RepoEntry icons = r.h.iconZip(ICONS, "a.png");
            r.h.publish(e, icons);
            if (!r.h.installDir.mkdirs())
                throw new IOException("mkdirs");
            File f = new File(r.h.installDir, "renamed by user.kmz");
            Files.write(f.toPath(), r.h.repo.content.get(e.sha()));
            File stranger = new File(r.h.installDir, "my own notes.kmz");
            Files.write(stranger.toPath(), "mine".getBytes(StandardCharsets.UTF_8));
            File iconCopy = new File(r.h.installDir, "S2U Map Icons.zip");
            Files.write(iconCopy.toPath(), r.h.repo.content.get(icons.sha()));
            r.h.platform.loaded.add(EngineHarness.canonical(f));
            r.h.platform.iconSets.add(r.h.platform.iconSetUid(iconCopy, null));
            if (!r.h.storeFile.getParentFile().mkdirs())
                throw new IOException("mkdirs");
            Files.write(r.h.storeFile.toPath(), "{corrupt".getBytes(StandardCharsets.UTF_8));
            r.step("before start: corrupt installed.json");
            r.h.start();
            r.step("started");
            r.h.advance(Tuning.MISSING_GRACE_MS * 2);
            r.step("settled");
            r.dump();
            return sb.toString();
        });
    }
}
