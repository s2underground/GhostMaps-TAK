package com.atakmap.android.ghostmaps.plugin.core;

import static org.junit.Assert.assertNotNull;

import com.atakmap.android.ghostmaps.plugin.core.port.Clock;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Shared test helpers. */
public final class Fixtures {

    /** Real repository listings captured from s2underground/GhostMaps. */
    public static final String MORNING_OCT_28 = "/ghostmaps-tree-2026-10-28.json";
    public static final String AFTERNOON_OCT_28 = "/ghostmaps-tree-2026-10-28-afternoon.json";
    public static final String MORNING_OCT_29 = "/ghostmaps-tree-2026-10-29.json";

    public static final String COMMIT = "0123456789abcdef0123456789abcdef01234567";

    private Fixtures() {
    }

    public static String resource(String name) throws IOException {
        try (InputStream in = Fixtures.class.getResourceAsStream(name)) {
            assertNotNull(name, in);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0)
                out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    public static Catalog real(String name) throws Exception {
        return TreeParser.parse(resource(name), COMMIT).catalog;
    }

    /** A 40-hex SHA made from a short label, so tests stay readable. */
    public static String sha(String label) {
        StringBuilder sb = new StringBuilder();
        for (char ch : label.toCharArray())
            sb.append(String.format("%02x", (int) ch & 0xff));
        while (sb.length() < 40)
            sb.append('0');
        return sb.substring(0, 40);
    }

    public static RepoEntry e(String path, String label) {
        return new RepoEntry(path, sha(label), 1000);
    }

    public static Catalog cat(RepoEntry... entries) {
        return new Catalog(COMMIT, Arrays.asList(entries));
    }

    public static InstallRecord managed(String path, String label, File local) {
        return new InstallRecord(InstallStore.newId(), path, sha(label), 1000,
                FileKind.fromFileName(path), local.getAbsolutePath(), null,
                InstallRecord.Origin.GHOSTMAPS, InstallRecord.State.ACTIVE, 1, 1, null);
    }

    public static InstallRecord legacy(String path, String label, File local) {
        return new InstallRecord(InstallStore.newId(), path, sha(label), 1000,
                FileKind.fromFileName(path), local.getAbsolutePath(), null,
                InstallRecord.Origin.LEGACY, InstallRecord.State.ACTIVE, 1, 1, null);
    }

    /** Writes a ZIP with the given entry names (contents are the names). */
    public static File zip(File f, List<String> names) throws IOException {
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f))) {
            for (String n : names)
                put(z, n, n.endsWith("/") ? new byte[0] : n.getBytes(StandardCharsets.UTF_8));
        }
        return f;
    }

    public static File zipWithXml(File f, String xml, String... images) throws IOException {
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f))) {
            put(z, "iconset.xml", xml.getBytes(StandardCharsets.UTF_8));
            for (String n : images)
                put(z, n, new byte[] { 1, 2, 3 });
        }
        return f;
    }

    /**
     * Adds an uncompressed entry with a fixed date, so the same entries
     * always make the same bytes (and the same git SHA) on any machine, in
     * any time zone, whatever the zlib version.
     */
    public static void put(ZipOutputStream z, String name, byte[] data) throws IOException {
        ZipEntry e = new ZipEntry(name);
        e.setMethod(ZipEntry.STORED);
        e.setSize(data.length);
        e.setCompressedSize(data.length);
        CRC32 crc = new CRC32();
        crc.update(data);
        e.setCrc(crc.getValue());
        // 2026-10-28 12:00 in the machine's own zone: ZIP dates are local, so this is the same everywhere
        e.setTime(new GregorianCalendar(2026, Calendar.OCTOBER, 28, 12, 0, 0).getTimeInMillis());
        z.putNextEntry(e);
        z.write(data);
        z.closeEntry();
    }

    /** Fixed or manually advanced time. */
    public static final class FakeClock implements Clock {
        private volatile long now;

        public FakeClock(long start) {
            now = start;
        }

        @Override
        public long now() {
            return now;
        }

        public void advance(long ms) {
            now += ms;
        }
    }
}
