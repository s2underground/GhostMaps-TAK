package com.atakmap.android.ghostmaps.plugin.core;

import static com.atakmap.android.ghostmaps.plugin.core.Fixtures.sha;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Golden files for the core: how every real file name is read, how the
 * three captured repository listings are catalogued and searched, what the
 * update planner decides between them, what the install store writes, and
 * the small helpers. Core refactor step 1 (tests only).
 */
public class CoreGoldenTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static final String[] LISTINGS = {
            Fixtures.MORNING_OCT_28, Fixtures.AFTERNOON_OCT_28, Fixtures.MORNING_OCT_29 };

    // ------------------------------------------------------------ file names

    @Test
    public void fileNames() throws Exception {
        Golden.check("core/filenames.txt", () -> {
            Set<String> names = new TreeSet<>();
            for (String l : LISTINGS)
                for (RepoEntry e : Fixtures.real(l).entries())
                    names.add(e.fileName());
            names.addAll(Arrays.asList(CRAFTED_NAMES));
            StringBuilder sb = new StringBuilder();
            sb.append("# FileName.parse, Formats.version / date / fileName, FileKind\n");
            for (String n : names) {
                FileName f = FileName.parse(n);
                sb.append(n).append('\n');
                sb.append("  product=").append(f.getProduct())
                        .append(" date=").append(f.getDate())
                        .append(f.hasDate() ? " (" + Formats.date(f.getDate()) + ")" : "")
                        .append(" version=").append(f.getVersion())
                        .append(" label=").append(Formats.version(f))
                        .append(" kind=").append(FileKind.fromFileName(n))
                        .append(" shown=").append(Formats.fileName(n))
                        .append(" normalized=").append(RepoEntry.normalize(f.getProduct()))
                        .append('\n');
            }
            return sb.toString();
        });
    }

    /** Shapes seen in other repositories and in the review, beyond the captured listings. */
    private static final String[] CRAFTED_NAMES = {
            "Iran_Kinetic_Events_October_15_2026_v1.kmz",
            "Iran_Kinetic_Events_October_15_2026_v12.kmz",
            "Iran Kinetic Events October 15, 2026.kmz",
            "Ukraine_Frontline_15th_October_2026.kml",
            "Ukraine_Frontline_15 Oct 2026.kml",
            "Ukraine_Frontline_27OCT2026.kmz",
            "Sudan_2026-10-27.kmz",
            "Sudan_2026_10_27.kmz",
            "Sudan_2026.10.27.kmz",
            "Sudan_10-27-2026.kmz",
            "Sudan_10.27.2026.kmz",
            "Sudan_20261027.kmz",
            "Sudan_20261340.kmz",
            "Sudan_February_30_2026.kmz",
            "Sudan_February_29_2028.kmz",
            "Haiti_October_2026.kmz",
            "Haiti_Sept_2026.kmz",
            "Haiti_Sep._3,_2026.kmz",
            "Gaza_October_15_2026_Export_1.kmz",
            "Gaza_October_15_2026_Export_v2.kmz",
            "Gaza_October_15_2026_Export.kmz",
            "Export_Plan.kmz",
            "Gaza_October_15_2026 (2).kmz",
            "Gaza_October_15_2026 - Copy.kmz",
            "Gaza_October_15_2026 - copy 3.kmz",
            "Kinetic_Activities_Last_30_Days.kmz",
            "Kinetic_Activities_Last_30_Days_v3.kmz",
            "v2.kmz",
            "2026-10-27.kmz",
            ".hidden.kmz",
            "noextension",
            "Icons.ZIP",
            "Ships_ICONS.zip",
            "MAP.KML",
            "Report.pdf",
            "İstanbul_Ekim_15_2026.kmz",
            "Iİıi_October_1_2026.kmz",
            "  spaced   name  October 1 2026 .kmz",
            "Mixed–dash — October 1 2026.kmz",
            "January_1_2026_and_December_31_2025.kmz",
    };

    // --------------------------------------------------------------- catalog

    @Test
    public void catalogOct28Morning() throws Exception {
        Golden.check("core/catalog-2026-10-28.txt", () -> catalogDump(Fixtures.MORNING_OCT_28));
    }

    @Test
    public void catalogOct28Afternoon() throws Exception {
        Golden.check("core/catalog-2026-10-28-afternoon.txt", () -> catalogDump(Fixtures.AFTERNOON_OCT_28));
    }

    @Test
    public void catalogOct29() throws Exception {
        Golden.check("core/catalog-2026-10-29.txt", () -> catalogDump(Fixtures.MORNING_OCT_29));
    }

    private static final String[] FILTERS = { "", "iran", "iran kinetic", "  IRAN   Kinetic ",
            "wildfire", "cip", "last 30", "archive", "icons", "2026", "zzz" };

    private static String catalogDump(String listing) throws Exception {
        TreeParser.Result parsed = TreeParser.parse(Fixtures.resource(listing), Fixtures.COMMIT);
        Catalog c = parsed.catalog;
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(listing).append(": TreeParser + Catalog\n");
        sb.append("commit=").append(c.commitSha()).append(" truncated=").append(parsed.truncated)
                .append(" size=").append(c.size()).append('\n');

        sb.append("\n## entries (newest first)\n");
        for (RepoEntry e : c.entries())
            entry(sb, e);

        sb.append("\n## groups (newest live, versions)\n");
        Set<String> groups = new LinkedHashSet<>();
        for (RepoEntry e : c.entries())
            groups.add(e.groupKey());
        for (String g : groups) {
            RepoEntry live = c.newestLive(g);
            sb.append(g.replace('\n', '|')).append(" -> ")
                    .append(live == null ? "(all archived)" : live.path()).append('\n');
            for (RepoEntry v : c.group(g))
                sb.append("    ").append(v.path()).append('\n');
        }

        for (String f : FILTERS) {
            sb.append("\n## latest(\"").append(f).append("\")\n");
            for (RepoEntry e : c.latest(f))
                sb.append(e.path()).append('\n');
            sb.append("## search(\"").append(f).append("\") count=").append(c.search(f).size()).append('\n');
        }

        sb.append("\n## folders\n");
        folders(sb, c, "");

        sb.append("\n## lookups\n");
        sb.append("find(missing)=").append(c.find("No/Such.kmz")).append('\n');
        sb.append("hasFolder(\"\")=").append(c.hasFolder("")).append(" hasFolder(No)=")
                .append(c.hasFolder("No")).append('\n');
        int n = 0;
        for (RepoEntry e : c.entries()) {
            if (n++ % 9 != 0)
                continue;
            sb.append(e.path()).append('\n');
            sb.append("  bySha=").append(paths(c.findBySha(e.sha().toUpperCase(java.util.Locale.US))))
                    .append('\n');
            sb.append("  byName=").append(paths(c.findByFileName(e.fileName().toUpperCase(java.util.Locale.US))))
                    .append('\n');
            sb.append("  versionsOf=").append(brief(c.versionsOf(e))).append('\n');
            sb.append("  loose=").append(brief(c.looselyRelated(e.looseProductKey()))).append('\n');
        }
        return sb.toString();
    }

    private static void folders(StringBuilder sb, Catalog c, String folder) {
        sb.append(folder.isEmpty() ? "(root)" : folder)
                .append(" name=").append(Formats.folderName(folder))
                .append(" shown=").append(Formats.folder(folder))
                .append(" files=").append(paths(c.filesIn(folder))).append('\n');
        for (Map.Entry<String, Integer> s : c.subfolders(folder).entrySet()) {
            sb.append("  sub ").append(s.getKey()).append(" (").append(s.getValue()).append(")\n");
        }
        for (String s : c.subfolders(folder).keySet())
            folders(sb, c, s);
    }

    private static void entry(StringBuilder sb, RepoEntry e) {
        sb.append(e.path()).append('\n');
        sb.append("  sha=").append(e.sha(), 0, 8).append(" size=").append(e.size())
                .append(" (").append(Formats.size(e.size())).append(") kind=").append(e.kind())
                .append(" folder=").append(e.folder()).append(" archived=").append(e.isArchived())
                .append(" scope=").append(e.scopeFolder()).append('\n');
        sb.append("  product=").append(e.name().getProduct()).append(" date=").append(e.name().getDate())
                .append(" version=").append(e.name().getVersion())
                .append(" group=").append(e.groupKey().replace('\n', '|'))
                .append(" loose=").append(e.looseProductKey().replace('\n', '|')).append('\n');
    }

    /** Count, newest and oldest (the full groups are listed above). */
    private static String brief(List<RepoEntry> l) {
        if (l.isEmpty())
            return "0";
        return l.size() + " newest=" + l.get(0).path() + " oldest=" + l.get(l.size() - 1).path();
    }

    private static String paths(List<RepoEntry> l) {
        List<String> out = new ArrayList<>();
        for (RepoEntry e : l)
            out.add(e.path());
        return out.toString();
    }

    // --------------------------------------------------------------- planner

    @Test
    public void planner() throws Exception {
        Golden.check("core/planner.txt", () -> {
            StringBuilder sb = new StringBuilder();
            File own = new File("/data/ghostmaps");
            Catalog morning = Fixtures.real(Fixtures.MORNING_OCT_28);
            Catalog afternoon = Fixtures.real(Fixtures.AFTERNOON_OCT_28);
            Catalog oct29 = Fixtures.real(Fixtures.MORNING_OCT_29);

            // 1. the newest of everything installed on the morning of Oct 28
            List<InstallRecord> latest = new ArrayList<>();
            int i = 0;
            for (RepoEntry e : morning.latest(""))
                latest.add(record("L" + (++i), e, own));
            sb.append("# Latest of Oct 28 morning installed (").append(latest.size()).append(" records)\n");
            plan(sb, "same listing", latest, morning);
            plan(sb, "Oct 28 afternoon", latest, afternoon);
            plan(sb, "Oct 29 morning", latest, oct29);

            // 2. every file of Oct 28 morning installed, archived ones included
            List<InstallRecord> all = new ArrayList<>();
            i = 0;
            for (RepoEntry e : morning.entries())
                all.add(record("A" + (++i), e, own));
            sb.append("\n# Every file of Oct 28 morning installed (").append(all.size()).append(" records)\n");
            plan(sb, "Oct 29 morning", all, oct29);

            // 3. one hand-made case for each outcome
            sb.append("\n# One case per outcome\n");
            synthetic(sb);
            return sb.toString();
        });
    }

    private static InstallRecord record(String id, RepoEntry e, File own) {
        return new InstallRecord(id, e.path(), e.sha(), e.size(), e.kind(),
                new File(own, e.fileName()).getPath(), null, InstallRecord.Origin.GHOSTMAPS,
                InstallRecord.State.ACTIVE, 1, 1, null);
    }

    private static void plan(StringBuilder sb, String title, List<InstallRecord> records, Catalog c) {
        List<UpdatePlanner.Status> st = UpdatePlanner.evaluateAll(records, c);
        sb.append("\n## against ").append(title).append('\n');
        for (UpdatePlanner.Status s : st)
            status(sb, s);
        sb.append("relinks=").append(UpdatePlanner.relinks(records, c)).append('\n');
        sb.append("updatePlan:\n");
        for (Map.Entry<String, List<String>> p : UpdatePlanner.updatePlan(st).entrySet())
            sb.append("  ").append(p.getKey()).append(" <- ").append(p.getValue()).append('\n');
        sb.append("countUpdates=").append(UpdatePlanner.countUpdates(st)).append('\n');
    }

    private static void status(StringBuilder sb, UpdatePlanner.Status s) {
        sb.append(s.record.id()).append(' ').append(s.record.repoPath()).append(": ").append(s.kind);
        if (s.target != null)
            sb.append(" target=").append(s.target.path());
        if (s.suggestion != null)
            sb.append(" suggestion=").append(s.suggestion.path());
        sb.append(" hasUpdate=").append(s.hasUpdate()).append('\n');
    }

    private static InstallRecord rec(String id, String path, String label, InstallRecord.Origin o) {
        return new InstallRecord(id, path, sha(label), 1000, FileKind.fromFileName(path),
                "/data/ghostmaps/" + path.substring(path.lastIndexOf('/') + 1), null, o,
                InstallRecord.State.ACTIVE, 1, 1, null);
    }

    private static RepoEntry e(String path, String label) {
        return Fixtures.e(path, label);
    }

    private static void synthetic(StringBuilder sb) {
        InstallRecord.Origin g = InstallRecord.Origin.GHOSTMAPS;
        // UP_TO_DATE
        caseOf(sb, "up to date", Fixtures.cat(e("Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2"),
                e("Iran/Archive/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1")),
                rec("u1", "Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2", g));
        // MOVED (same bytes elsewhere, same name preferred, live preferred)
        caseOf(sb, "moved to another folder", Fixtures.cat(
                e("Middle East/Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2"),
                e("Middle East/Iran/Archive/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2"),
                e("Other/renamed.kmz", "a2")),
                rec("m1", "Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2", g));
        caseOf(sb, "moved and renamed", Fixtures.cat(e("Other/renamed.kmz", "a2")),
                rec("m2", "Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2", g));
        caseOf(sb, "moved into an archive only", Fixtures.cat(
                e("Iran/Archive/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2")),
                rec("m3", "Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2", g));
        // CHANGED
        caseOf(sb, "rolling file changed in place", Fixtures.cat(e("CIP/Kinetic_Activities_Last_30_Days.kmz", "b2")),
                rec("c1", "CIP/Kinetic_Activities_Last_30_Days.kmz", "b1", g));
        caseOf(sb, "dated file changed in place, nothing newer", Fixtures.cat(
                e("Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a3"),
                e("Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a0")),
                rec("c2", "Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2", g));
        // NEWER_VERSION
        caseOf(sb, "newer version in the same folder", Fixtures.cat(
                e("Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1"),
                e("Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2")),
                rec("n1", "Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1", g));
        caseOf(sb, "changed in place but a newer one exists", Fixtures.cat(
                e("Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a9"),
                e("Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2")),
                rec("n2", "Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1", g));
        caseOf(sb, "deleted, newer version in its folder", Fixtures.cat(
                e("Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2")),
                rec("n3", "Iran/Iran_Kinetic_Events_September_7_2026_v1.kmz", "z", g));
        caseOf(sb, "higher v-number same day", Fixtures.cat(
                e("Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2"),
                e("Iran/Iran_Kinetic_Events_October_15_2026_v2.kmz", "a3")),
                rec("n4", "Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2", g));
        caseOf(sb, "newer one only in an archive is ignored", Fixtures.cat(
                e("Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1"),
                e("Iran/Archive/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2")),
                rec("n5", "Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1", g));
        caseOf(sb, "same name in another folder is not an update", Fixtures.cat(
                e("Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1"),
                e("Iraq/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2")),
                rec("n6", "Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1", g));
        // SUPERSEDED
        caseOf(sb, "newer version installed too", Fixtures.cat(
                e("Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1"),
                e("Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2")),
                rec("s1", "Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1", g),
                rec("s2", "Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2", g));
        // GONE (+ suggestion)
        caseOf(sb, "gone, same file name elsewhere", Fixtures.cat(
                e("Elsewhere/Iran_Kinetic_Events_October_15_2026_v1.kmz", "x1"),
                e("Elsewhere/Archive/Iran_Kinetic_Events_October_15_2026_v1.kmz", "x0")),
                rec("g1", "Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2", g));
        caseOf(sb, "gone, same product name elsewhere", Fixtures.cat(
                e("Elsewhere/Iran_Kinetic_Events_October_20_2026_v1.kmz", "x2")),
                rec("g2", "Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2", g));
        caseOf(sb, "gone, nothing related", Fixtures.cat(e("Other/Thing.kmz", "o1")),
                rec("g3", "Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2", g));
        caseOf(sb, "icon set gone, map of same name elsewhere is not suggested", Fixtures.cat(
                e("Elsewhere/Ships.kmz", "k1")),
                rec("g4", "Icons/Ships.zip", "i1", g));
        // UNMANAGED
        caseOf(sb, "legacy install", Fixtures.cat(e("Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a3")),
                rec("x1", "Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1", InstallRecord.Origin.LEGACY));
        // relinks: a move onto a path another record holds is skipped
        caseOf(sb, "relink collision", Fixtures.cat(
                e("New/A.kmz", "p1"), e("New/B.kmz", "p2")),
                rec("r1", "Old/A.kmz", "p1", g),
                rec("r2", "New/A.kmz", "p9", g),
                rec("r3", "Old/B.kmz", "p2", g));
        // update all: two old versions share one download
        caseOf(sb, "update all shares one download", Fixtures.cat(
                e("Iran/Iran_Kinetic_Events_October_20_2026_v1.kmz", "a5"),
                e("Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1"),
                e("Iran/Archive/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2")),
                rec("w1", "Iran/Iran_Kinetic_Events_October_10_2026_v1.kmz", "a1", g),
                rec("w2", "Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", "a2", g));
    }

    private static void caseOf(StringBuilder sb, String title, Catalog c, InstallRecord... records) {
        List<InstallRecord> l = Arrays.asList(records);
        sb.append("\n## ").append(title).append('\n');
        for (InstallRecord r : records)
            sb.append("  locateSameContent(").append(r.id()).append(")=")
                    .append(path(UpdatePlanner.locateSameContent(r, c))).append('\n');
        plan(sb, title, l, c);
    }

    private static String path(RepoEntry e) {
        return e == null ? "null" : e.path();
    }

    // ----------------------------------------------------------------- store

    @Test
    public void installStore() throws Exception {
        Golden.check("core/store.txt", () -> {
            StringBuilder sb = new StringBuilder();
            File root = tmp.newFolder();
            File own = new File(root, "GhostMaps");
            File other = new File(root, "elsewhere");
            if (!own.mkdirs() || !other.mkdirs())
                throw new IllegalStateException("mkdirs");
            Golden.Normalizer norm = new Golden.Normalizer().path(root, "<root>");
            Fixtures.FakeClock clock = new Fixtures.FakeClock(1761650000000L);
            File storeFile = new File(root, "installed.json");

            sb.append("# InstallStore: what installed.json looks like on disk\n");
            InstallStore s = new InstallStore(storeFile, own, clock);
            sb.append("\n## empty store: size=").append(s.size()).append(" recovered=")
                    .append(s.recoveredFromCorruption()).append(" fileExists=").append(storeFile.exists())
                    .append('\n');

            InstallRecord a = new InstallRecord(InstallStore.newId(),
                    "Iran/Iran_Kinetic_Events_October_15_2026_v1.kmz", sha("a2"), 123456,
                    FileKind.MAP_LAYER, new File(own, "Iran_Kinetic_Events_October_15_2026_v1.kmz").getPath(),
                    null, InstallRecord.Origin.GHOSTMAPS, InstallRecord.State.PLACED, 1761650000000L,
                    1761650000000L, null);
            InstallRecord b = new InstallRecord(InstallStore.newId(), "Icons/Ships \"quoted\" é/ü.zip",
                    sha("i1"), 999, FileKind.ICON_SET, new File(own, "Ships.zip").getPath(),
                    "ships-uid-1", InstallRecord.Origin.GHOSTMAPS, InstallRecord.State.ACTIVE,
                    1761650001000L, 1761650001000L, Arrays.asList(a.id(), "old-id"));
            InstallRecord c = new InstallRecord(InstallStore.newId(), "CIP/Kinetic_Activities_Last_30_Days.kml",
                    "", -1, FileKind.MAP_LAYER, new File(other, "Kinetic.kml").getPath(), null,
                    InstallRecord.Origin.LEGACY, InstallRecord.State.ACTIVE, 0, 0,
                    Collections.<String>emptyList());
            s.put(a);
            s.put(b);
            s.put(c);
            fileDump(sb, "after three puts", storeFile, norm);
            s.put(a.withState(InstallRecord.State.IMPORT_REQUESTED, 1761650002000L));
            s.put(b.withRepoPath("Icons/Ships.zip").withIconSetUid("ships-uid-2"));
            s.remove(c.id());
            s.remove("no-such-id");
            fileDump(sb, "after state change, re-point, remove", storeFile, norm);
            sb.append("findByRepoPath(Icons/Ships.zip)=")
                    .append(norm.apply(String.valueOf(s.findByRepoPath("Icons/Ships.zip")))).append('\n');
            sb.append("findByRepoPath(missing)=").append(s.findByRepoPath("missing")).append('\n');

            InstallStore reread = new InstallStore(storeFile, own, clock);
            sb.append("\n## reloaded\n");
            records(sb, reread, norm);

            // version 1 file from early test builds
            File v1 = new File(root, "v1.json");
            write(v1, "{\"installed\":[{\"repoPath\":\"Iran/A_October_1_2026.kmz\",\"sha\":\"" + sha("v1")
                    + "\",\"size\":10,\"localPath\":\"" + new File(own, "A.kmz").getPath()
                    + "\",\"contentType\":\"kml\",\"mimeType\":\"x\",\"installedAt\":1700000000000},"
                    + "{\"repoPath\":\"Iran/B.kml\",\"localPath\":\"" + new File(other, "B.kml").getPath()
                    + "\"},"
                    + "{\"repoPath\":\"Iran/notes.txt\",\"localPath\":\"/x/notes.txt\"},"
                    + "{\"repoPath\":\"\",\"localPath\":\"/x/y.kmz\"}]}");
            InstallStore m = new InstallStore(v1, own, clock);
            sb.append("\n## version 1 migrated: recovered=").append(m.recoveredFromCorruption()).append('\n');
            records(sb, m, norm);
            fileDump(sb, "version 1 file after migration", v1, norm);

            // damaged record in a v2 file
            File damaged = new File(root, "damaged.json");
            write(damaged, "{\"version\":2,\"installed\":[{\"id\":\"ok\",\"repoPath\":\"A.kmz\",\"kind\":\"MAP_LAYER\","
                    + "\"localPath\":\"/x/A.kmz\",\"origin\":\"GHOSTMAPS\",\"state\":\"ACTIVE\"},"
                    + "{\"id\":\"bad\",\"repoPath\":\"B.kmz\",\"kind\":\"SPREADSHEET\",\"localPath\":\"/x/B.kmz\","
                    + "\"origin\":\"GHOSTMAPS\",\"state\":\"ACTIVE\"},"
                    + "{\"id\":\"nopath\",\"kind\":\"MAP_LAYER\",\"localPath\":\"/x/C.kmz\",\"origin\":\"LEGACY\","
                    + "\"state\":\"ACTIVE\"}]}");
            InstallStore d = new InstallStore(damaged, own, clock);
            sb.append("\n## damaged records: recovered=").append(d.recoveredFromCorruption()).append('\n');
            records(sb, d, norm);

            // unreadable main file, good backup
            File corrupt = new File(root, "corrupt.json");
            InstallStore cs = new InstallStore(corrupt, own, clock);
            cs.put(a);
            cs.put(b); // the second save leaves the first as corrupt.json.bak
            write(corrupt, "{\"version\":2,\"installed\":[{\"id\":");
            InstallStore restored = new InstallStore(corrupt, own, clock);
            sb.append("\n## corrupt main file, backup restored: recovered=")
                    .append(restored.recoveredFromCorruption()).append('\n');
            records(sb, restored, norm);
            sb.append("files: ").append(listing(root)).append('\n');
            fileDump(sb, "restored main file", corrupt, norm);

            // unreadable main file and backup
            File both = new File(root, "both.json");
            write(both, "not json");
            write(new File(root, "both.json.bak"), "also not json");
            clock.advance(5000);
            InstallStore lost = new InstallStore(both, own, clock);
            sb.append("\n## main and backup unreadable: size=").append(lost.size()).append(" recovered=")
                    .append(lost.recoveredFromCorruption()).append('\n');
            sb.append("files: ").append(listing(root)).append('\n');

            sb.append("\n## isInside\n");
            sb.append("own file=").append(InstallStore.isInside(new File(own, "x.kmz"), own)).append('\n');
            sb.append("nested=").append(InstallStore.isInside(new File(own, "a/b/x.kmz"), own)).append('\n');
            sb.append("dot-dot=").append(InstallStore.isInside(new File(own, "../elsewhere/x.kmz"), own))
                    .append('\n');
            sb.append("prefix twin=").append(InstallStore.isInside(new File(root, "GhostMaps2/x.kmz"), own))
                    .append('\n');
            sb.append("null dir=").append(InstallStore.isInside(new File(own, "x.kmz"), null)).append('\n');
            sb.append("the dir itself=").append(InstallStore.isInside(own, own)).append('\n');
            return sb.toString();
        });
    }

    private static void records(StringBuilder sb, InstallStore s, Golden.Normalizer norm) {
        for (InstallRecord r : s.all()) {
            sb.append(norm.apply(r.toString())).append(" sha=").append(r.sha().isEmpty() ? "-" : r.sha().substring(0, 8))
                    .append(" size=").append(r.size()).append(" kind=").append(r.kind())
                    .append(" uid=").append(r.iconSetUid()).append(" origin=").append(r.origin())
                    .append(" managed=").append(r.isManaged()).append(" since=").append(r.stateSince())
                    .append(" at=").append(r.installedAt()).append(" replaces=")
                    .append(norm.apply(r.replaces().toString())).append('\n');
        }
    }

    private static void fileDump(StringBuilder sb, String title, File f, Golden.Normalizer norm)
            throws Exception {
        sb.append("\n## ").append(title).append(" (").append(f.getName()).append(")\n");
        sb.append(norm.apply(new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)))
                .append("\n## end\n");
    }

    private static String listing(File dir) {
        String[] names = dir.list();
        List<String> l = names == null ? new ArrayList<String>() : new ArrayList<>(Arrays.asList(names));
        Collections.sort(l);
        return l.toString();
    }

    private static void write(File f, String text) throws Exception {
        try (OutputStream out = new FileOutputStream(f)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    // ------------------------------------------------------------ small parts

    @Test
    public void smallParts() throws Exception {
        Golden.check("core/parts.txt", () -> {
            StringBuilder sb = new StringBuilder();
            File root = tmp.newFolder();

            sb.append("# Formats.size\n");
            for (long b : new long[] { -1, 0, 1, 999, 1000, 1023, 1024, 1536, 10239, 10240, 102400,
                    1048575, 1048576, 1572864, 10485760, 123456789, 1073741824L, 5368709120L, 1099511627776L })
                sb.append(b).append(" -> ").append(Formats.size(b)).append('\n');

            sb.append("\n# Formats.date\n");
            for (int d : new int[] { 0, 20261027, 20260100, 20261200, 20260101, 20251231, 19990704 })
                sb.append(d).append(" -> ").append(Formats.date(d)).append('\n');

            sb.append("\n# Formats.folder / folderName\n");
            for (String p : new String[] { "", "Iran", "Iran/Archive", "Middle East/Iran/Kinetic Events",
                    "A_B_C/d_e", "x/" })
                sb.append('"').append(p).append("\" -> folder=").append(Formats.folder(p))
                        .append(" name=").append(Formats.folderName(p)).append('\n');

            sb.append("\n# LocalNames.unique\n");
            Set<String> taken = new HashSet<>(Arrays.asList("a.kmz", "a (2).kmz", "ships.zip", "file.kmz",
                    "noext"));
            for (String n : new String[] { "b.kmz", "A.kmz", "Ships.ZIP", "bad:name?.kmz", "tab\there.kmz",
                    " spaced .kmz", ".kmz", "", "back\\slash/x.kmz", "noext", "NOEXT", "İ.kmz" })
                sb.append('"').append(n).append("\" -> \"").append(LocalNames.unique(n, taken)).append("\"\n");

            sb.append("\n# isArchiveFolderName\n");
            for (String s : new String[] { "Archive", "archives", "Archived", "Archived Incidents", "0_Archive",
                    "01 - Archive", "2025 Archive", "Old_Archives", "Archiver", "Not archive stuff",
                    "ARCHIVE", " Archive ", "Iran" })
                sb.append('"').append(s).append("\" -> ").append(RepoEntry.isArchiveFolderName(s)).append('\n');

            sb.append("\n# OtherSources.matching\n");
            OtherSources os = new OtherSources(Arrays.asList(
                    "/sdcard/atak/overlays/Iran_Kinetic_Events_October_1_2026_v1.kmz",
                    "/sdcard/Download/iran kinetic events.KML",
                    "/sdcard/atak/overlays/Ships.zip",
                    "/sdcard/atak/overlays/Other.kmz"));
            for (String p : new String[] { "Iran/Iran_Kinetic_Events_October_15_2026_v2.kmz", "Other/Other.kml",
                    "Icons/Ships.zip", "Nope.kmz" })
                sb.append(p).append(" -> ").append(os.matching(new RepoEntry(p, "", 0))).append('\n');
            sb.append("NONE -> ").append(OtherSources.NONE.matching(new RepoEntry("Other.kmz", "", 0))).append('\n');

            sb.append("\n# DeviceState\n");
            DeviceState ds = new DeviceState(Arrays.asList("/a.kmz"), Arrays.asList("uid1"), false);
            sb.append("loaded(/a.kmz)=").append(ds.isLoaded("/a.kmz")).append(" loaded(/b)=")
                    .append(ds.isLoaded("/b")).append(" icons(uid1)=").append(ds.hasIconSet("uid1"))
                    .append(" icons(null)=").append(ds.hasIconSet(null)).append(" storage=")
                    .append(ds.storageAvailable()).append('\n');

            sb.append("\n# GitBlobHasher\n");
            byte[][] blobs = { new byte[0], "hello\n".getBytes(StandardCharsets.UTF_8), new byte[100000] };
            for (byte[] blob : blobs) {
                GitBlobHasher h = new GitBlobHasher(blob.length);
                for (int off = 0; off < blob.length; off += 4096)
                    h.update(blob, off, Math.min(4096, blob.length - off));
                String of = GitBlobHasher.of(blob);
                File f = new File(root, "blob" + blob.length);
                write(f, new String(blob, StandardCharsets.ISO_8859_1));
                sb.append(blob.length).append(" bytes: ").append(h.hex()).append(" bytesHashed=")
                        .append(h.bytesHashed()).append(" of(bytes)=").append(of).append(" of(file)=")
                        .append(GitBlobHasher.of(f)).append(" matchesUpper=")
                        .append(h.matches(of.toUpperCase(java.util.Locale.US))).append(" matchesOther=")
                        .append(h.matches(sha("x"))).append('\n');
            }

            sb.append("\n# MapLayerInspector.problem\n");
            String[][] layers = {
                    { "ok.kmz", "PK\u0003\u0004rest" },
                    { "ok.kml", "<?xml version=\"1.0\"?><kml/>" },
                    { "bom.kml", "ï»¿  \n<kml/>" },
                    { "space.kml", "   \n\t<kml/>" },
                    { "html.kmz", "<!DOCTYPE html>" },
                    { "html.kml", "Not Found" },
                    { "lfs.kmz", "version https://git-lfs.github.com/spec/v1\noid sha256:abc" },
                    { "empty.kmz", "" },
                    { "upper.KMZ", "PK\u0003\u0004" },
                    { "short.kmz", "PK" },
                    { "notes.txt", "hello" } };
            for (String[] l : layers) {
                File f = new File(root, l[0]);
                write(f, l[1]);
                byte[] raw = l[1].getBytes(StandardCharsets.ISO_8859_1);
                try (OutputStream out = new FileOutputStream(f)) {
                    out.write(raw);
                }
                sb.append(l[0]).append(" -> ").append(MapLayerInspector.problem(f, l[0])).append('\n');
            }
            sb.append("missing.kmz -> ").append(MapLayerInspector.problem(new File(root, "missing.kmz"),
                    "missing.kmz")).append('\n');

            sb.append("\n# IconSetInspector.inspect\n");
            String xml = "<?xml version=\"1.0\"?><iconset version=\"1\" name=\"Ships\" uid=\" ships-uid \" "
                    + "default_group=\"x\"/>";
            iconSet(sb, Fixtures.zipWithXml(new File(root, "good.zip"), xml, "a.png", "sub/b.jpg", "c.JPEG",
                    "d.gif", "e.bmp"));
            iconSet(sb, Fixtures.zipWithXml(new File(root, "nested-xml.zip"), xml, "a.png"));
            iconSet(sb, Fixtures.zip(new File(root, "no-xml.zip"), Arrays.asList("a.png", "dir/",
                    "__MACOSX/._a.png", ".DS_Store", "Thumbs.db", "desktop.ini")));
            iconSet(sb, Fixtures.zip(new File(root, "sub-xml.zip"), Arrays.asList("x/iconset.xml", "a.png")));
            iconSet(sb, Fixtures.zip(new File(root, "data-package.zip"), Arrays.asList("MANIFEST/manifest.xml",
                    "a.png")));
            iconSet(sb, Fixtures.zip(new File(root, "unsafe.zip"), Arrays.asList("a.png", "../evil.png")));
            iconSet(sb, Fixtures.zip(new File(root, "no-images.zip"), Arrays.asList("iconset.xml")));
            File notZip = new File(root, "not-a-zip.zip");
            write(notZip, "<!DOCTYPE html>");
            iconSet(sb, notZip);
            return sb.toString();
        });
    }

    private static void iconSet(StringBuilder sb, File zip) {
        IconSetInspector.Result r = IconSetInspector.inspect(zip);
        String reason = r.reason == null ? null : r.reason.replaceAll("\\(.*\\)", "(<zip error>)");
        sb.append(zip.getName()).append(" -> valid=").append(r.valid).append(" icons=").append(r.iconCount)
                .append(" uid=").append(r.declaredUid).append(" reason=").append(reason).append('\n');
    }
}
