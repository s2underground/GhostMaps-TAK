package com.atakmap.android.ghostmaps.plugin.net;

import com.atakmap.android.ghostmaps.plugin.core.Fixtures;
import com.atakmap.android.ghostmaps.plugin.core.Golden;
import com.atakmap.android.ghostmaps.plugin.core.Listing;
import com.atakmap.android.ghostmaps.plugin.core.RepoEntry;
import com.atakmap.android.ghostmaps.plugin.core.port.CancelToken;
import com.atakmap.android.ghostmaps.plugin.core.port.Net;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Golden files for the GitHub client: every request it makes (with its own
 * headers) and the answers it gets, for listings, conditional checks, branch
 * changes, rate limits and downloads that resume, retry, or fail; plus what
 * it saves on disk. Core refactor step 1 (tests only).
 *
 * <p>Three things come from the machine and are masked: the clock time in
 * the rate-limit message (device language and time zone), the date line
 * java.util.Properties writes at the top of listing.properties, and Java's
 * own wording for a refused connection.</p>
 */
public class HttpGoldenTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static final String PATH = "Incident Response (KMZs)/Coeur d'Alene, Idaho - June 29, 2025/Map v1.kmz";
    private static final String ICONS = "Ref/S2U Map Icons.zip";

    /** One recorded session against a fresh fake GitHub. */
    private final class Rec implements AutoCloseable {
        final FakeGitHub gh = new FakeGitHub();
        final File data;
        final Golden.Normalizer norm;
        final Fixtures.FakeClock clock = new Fixtures.FakeClock(1_761_650_000_000L);
        final List<Long> sleeps = new ArrayList<>();
        final StringBuilder sb;
        int seen;

        Rec(StringBuilder sb, String title) throws Exception {
            this.sb = sb;
            File root = tmp.newFolder();
            data = new File(root, "data");
            if (!data.mkdirs())
                throw new IOException("mkdirs");
            norm = new Golden.Normalizer().path(root, "<root>");
            gh.files.put(PATH, FakeGitHub.bytes(300_000, 7));
            gh.files.put(ICONS, FakeGitHub.bytes(1000, 3));
            gh.files.put("README.md", FakeGitHub.bytes(10, 1));
            sb.append("\n## ").append(title).append('\n');
        }

        RepoClient client() {
            return new RepoClient(gh.apiBase(), gh.rawBase(), "o", "r", "main", data, clock,
                    new RepoClient.Sleeper() {
                        @Override
                        public void sleep(long ms) {
                            sleeps.add(ms - ms % 1000); // the random part (under a second) left out
                        }
                    });
        }

        void refresh(RepoClient c, String what) {
            sb.append("\n### refresh: ").append(what).append('\n');
            try {
                listing(c.refresh());
            } catch (IOException e) {
                sb.append("threw ").append(e.getClass().getSimpleName()).append(": ")
                        .append(mask(e.getMessage())).append('\n');
            }
            requests();
        }

        void listing(Listing l) {
            sb.append("listing: ").append(l.catalog.size()).append(" files @ ").append(l.catalog.commitSha())
                    .append(" checkedAt=").append(l.checkedAt).append(" truncated=").append(l.truncated)
                    .append(" notice=").append(mask(l.notice)).append('\n');
            for (RepoEntry e : l.catalog.entries())
                sb.append("  ").append(e.path()).append(" sha=").append(e.sha()).append(" size=").append(e.size())
                        .append('\n');
        }

        void download(RepoClient c, RepoEntry e, String what) {
            download(c, e, what, null, new CancelToken());
        }

        void download(RepoClient c, RepoEntry e, String what, Net.Progress p, CancelToken t) {
            sb.append("\n### download: ").append(what).append('\n');
            File dest = new File(data.getParentFile(), "out.kmz");
            final long[] last = { -1, -1 };
            final int[] reports = { 0 };
            Net.Progress progress = new Net.Progress() {
                @Override
                public void onProgress(long done, long total) {
                    reports[0]++;
                    last[0] = done;
                    last[1] = total;
                    if (p != null)
                        p.onProgress(done, total);
                }
            };
            try {
                c.download(e, gh.commit, dest, progress, t);
                byte[] got = Files.readAllBytes(dest.toPath());
                sb.append("saved ").append(got.length).append(" bytes, identical=")
                        .append(Arrays.equals(got, gh.files.get(e.path()))).append('\n');
            } catch (IOException ex) {
                sb.append("threw ").append(ex.getClass().getSimpleName()).append(": ")
                        .append(mask(ex.getMessage())).append('\n');
            }
            sb.append("progress: ").append(reports[0] > 0 ? "reported, last " + last[0] + "/" + last[1] : "none")
                    .append('\n');
            sb.append("retry waits: ").append(sleeps).append('\n');
            sleeps.clear();
            sb.append("out.kmz exists=").append(dest.exists()).append('\n');
            requests();
            if (dest.exists() && !dest.delete())
                throw new IllegalStateException("delete");
        }

        void requests() {
            List<String> all = new ArrayList<>(gh.requests);
            for (String r : all.subList(seen, all.size()))
                sb.append("  ").append(r).append('\n');
            seen = all.size();
        }

        void files() throws IOException {
            sb.append("\n### saved files\n");
            List<String> names = new ArrayList<>();
            list(data, "data", names);
            java.util.Collections.sort(names);
            sb.append(names).append('\n');
            File meta = new File(data, "listing.properties");
            if (meta.isFile()) {
                sb.append("listing.properties:\n");
                for (String line : read(meta).replace("\r\n", "\n").split("\n")) {
                    if (line.startsWith("#") && !line.startsWith("#GhostMaps"))
                        line = "#<date written by java.util.Properties>";
                    sb.append("  ").append(line).append('\n');
                }
            }
            File tree = new File(data, "tree.json");
            if (tree.isFile())
                sb.append("tree.json:\n  ").append(read(tree)).append('\n');
        }

        private void list(File dir, String rel, List<String> out) {
            File[] kids = dir.listFiles();
            if (kids == null)
                return;
            for (File f : kids) {
                if (f.isDirectory())
                    list(f, rel + "/" + f.getName(), out);
                else if (f.getName().startsWith("listing.properties"))
                    out.add(rel + "/" + f.getName()); // its date line's length depends on the machine
                else
                    out.add(rel + "/" + f.getName() + " (" + f.length() + ")");
            }
        }

        String mask(String text) {
            if (text == null)
                return "null";
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US);
            iso.setTimeZone(TimeZone.getTimeZone("UTC"));
            String t = text.replaceAll("resets at [^;.]*", "resets at <device's local time for "
                    + iso.format(new Date(1_900_000_000_000L)) + ">");
            t = t.replaceAll("Couldn't reach GitHub \\([^)]*\\)", "Couldn't reach GitHub (<Java's message>)");
            return norm.apply(t);
        }

        @Override
        public void close() {
            gh.close();
        }
    }

    private static String read(File f) throws IOException {
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    @Test
    public void listings() throws Exception {
        Golden.check("net/listings.txt", () -> {
            StringBuilder sb = new StringBuilder("# GitHub client: listings\n");
            try (Rec r = new Rec(sb, "first listing, unchanged, new commit, rate limit")) {
                RepoClient c = r.client();
                sb.append("cached before anything: ").append(c.cached()).append('\n');
                r.refresh(c, "first time");
                r.files();
                r.clock.advance(60_000);
                r.refresh(c, "nothing changed (conditional request)");
                r.gh.files.put("New/Thing_October_29_2026.kmz", FakeGitHub.bytes(10, 2));
                r.gh.commit = "2222222222222222222222222222222222222222";
                r.clock.advance(60_000);
                r.refresh(c, "new commit");
                r.files();
                r.gh.rateLimited = true;
                r.clock.advance(60_000);
                r.refresh(c, "rate limited");
                r.gh.rateLimited = false;
                sb.append("\ncached(): ");
                r.listing(c.cached());
                r.files();
            }
            try (Rec r = new Rec(sb, "branch missing, default branch unchanged")) {
                RepoClient c = r.client();
                r.refresh(c, "first time");
                r.gh.branch = "gone";
                r.refresh(c, "main is gone, default branch still main");
                r.gh.branch = "main";
                r.refresh(c, "main is back");
            }
            try (Rec r = new Rec(sb, "renamed default branch is followed, then main again")) {
                r.gh.branch = "trunk";
                r.gh.defaultBranch = "trunk";
                RepoClient c = r.client();
                r.refresh(c, "main missing, default is trunk");
                r.files();
                r.gh.branch = "main";
                r.gh.defaultBranch = "main";
                r.gh.commit = "3333333333333333333333333333333333333333";
                r.refresh(c, "main exists again");
                r.files();
            }
            try (Rec r = new Rec(sb, "offline with nothing saved")) {
                r.gh.close();
                r.refresh(r.client(), "server unreachable");
            }
            try (Rec r = new Rec(sb, "rate limited with nothing saved")) {
                r.gh.rateLimited = true;
                r.refresh(r.client(), "first time, rate limited");
            }
            try (Rec r = new Rec(sb, "a list saved by an older build is ignored")) {
                Files.write(new File(r.data, "tree.json").toPath(), "{\"tree\":[]}".getBytes(StandardCharsets.UTF_8));
                RepoClient c = r.client();
                sb.append("cached: ").append(c.cached()).append('\n');
                r.refresh(c, "fetches afresh");
            }
            sb.append("\n## path encoding\n");
            for (String p : new String[] { "A B/Coeur d'Alene, Idaho/x (1).kmz", PATH, "Ünïcødé/100% + more#1?.kmz",
                    "plain/path.kmz" })
                sb.append(p).append(" -> ").append(RepoClient.encodePath(p)).append('\n');
            return sb.toString();
        });
    }

    @Test
    public void downloads() throws Exception {
        Golden.check("net/downloads.txt", () -> {
            StringBuilder sb = new StringBuilder("# GitHub client: downloads\n");
            try (Rec r = new Rec(sb, "downloads")) {
                RepoClient c = r.client();
                r.refresh(c, "first time");
                RepoEntry e = c.cached().catalog.find(PATH);
                RepoEntry icons = c.cached().catalog.find(ICONS);
                r.download(c, e, "awkward path, verified");
                r.download(c, icons, "icon set");

                r.gh.rawCutAfter = 100_000;
                r.download(c, e, "connection dropped after 100000 bytes: resumes with a range");

                r.gh.raw500s = 2;
                r.download(c, e, "two server errors: retried");

                r.gh.raw500s = 10;
                r.download(c, e, "server errors that don't stop: gives up with advice");
                r.gh.raw500s = 0;

                File part = new File(c.downloadDir(), e.sha() + ".part");
                Files.write(part.toPath(), Arrays.copyOf(r.gh.files.get(PATH), 50_000));
                r.gh.ignoreRange = true;
                r.download(c, e, "half-downloaded file, server ignores the range: starts over");
                r.gh.ignoreRange = false;

                Files.write(part.toPath(), Arrays.copyOf(r.gh.files.get(PATH), 50_000));
                r.gh.wrongContentRange = true;
                r.download(c, e, "server answers a different range: never spliced");
                r.gh.wrongContentRange = false;

                byte[] bad = r.gh.files.get(PATH).clone();
                bad[1234] ^= 1;
                r.gh.corruptBody = bad;
                r.download(c, e, "one flipped bit: rejected and discarded");
                sb.append("part file left: ").append(part.exists()).append('\n');
                r.download(c, e, "clean retry");

                final CancelToken t = new CancelToken();
                int at = r.sb.length();
                r.download(c, e, "cancelled during the download", new Net.Progress() {
                    @Override
                    public void onProgress(long done, long total) {
                        t.cancel();
                    }
                }, t);
                sb.append("part file kept for resuming: ").append(part.isFile()).append('\n');
                r.download(c, e, "after cancelling: resumes");
                // where the cancelled download stopped depends on how the socket delivered the bytes
                String tail = r.sb.substring(at).replaceAll("last \\d+/300000\n", "last <kept>/300000\n")
                        .replace("last <kept>/300000\nretry waits: []\nout.kmz exists=true",
                                "last 300000/300000\nretry waits: []\nout.kmz exists=true")
                        .replaceAll("bytes=\\d+-", "bytes=<kept>-");
                r.sb.setLength(at);
                for (String line : tail.split("\n", -1)) {
                    if (line.contains("bytes=<kept>-"))
                        line = line.replaceAll("Content-Range: bytes \\d+-", "Content-Range: bytes <kept>-")
                                .replaceAll("\\(\\d+ bytes\\)", "(<rest> bytes)");
                    r.sb.append(line).append('\n');
                }
                r.sb.setLength(r.sb.length() - 1);

                r.gh.redirectRawElsewhere = true;
                r.download(c, e, "redirected away from the configured host: refused");
                r.gh.redirectRawElsewhere = false;

                r.gh.files.remove(PATH);
                r.download(c, e, "file no longer at that commit");

                sb.append("\n### a commit that isn't a SHA\n");
                try {
                    c.download(icons, "main", new File(r.data, "x"), null, new CancelToken());
                } catch (IOException ex) {
                    sb.append("threw: ").append(ex.getMessage()).append('\n');
                }
                r.requests();

                File stale = new File(c.downloadDir(), "0000000000000000000000000000000000000000.part");
                Files.write(stale.toPath(), new byte[] { 1 });
                if (!stale.setLastModified(r.clock.now() - RepoClient.STALE_PART_MS - 1))
                    throw new IOException("setLastModified");
                File fresh = new File(c.downloadDir(), "1111111111111111111111111111111111111111.part");
                Files.write(fresh.toPath(), new byte[] { 1 });
                if (!fresh.setLastModified(r.clock.now()))
                    throw new IOException("setLastModified");
                File junk = new File(c.downloadDir(), "leftover.tmp");
                Files.write(junk.toPath(), new byte[] { 1 });
                c.cleanDownloads();
                sb.append("\n### cleanDownloads\n");
                r.files();
            }
            return sb.toString();
        });
    }
}
