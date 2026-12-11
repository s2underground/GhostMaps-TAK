package com.atakmap.android.ghostmaps.plugin.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Golden files: everything GhostMaps produces for a fixed set of inputs,
 * as text checked into {@code app/src/test/resources/golden/}. A test fails
 * on any difference, so a refactor can't change what users see or what is
 * written to the device without the diff showing it.
 *
 * <p>Each generator runs twice, under two very different machine settings
 * (US English in UTC, and Turkish in Nepal's +05:45 zone; Turkish has its
 * own rules for upper and lower case I). Both runs must produce identical
 * text, which proves the output doesn't depend on the device's language or
 * time zone.</p>
 *
 * <p>Regenerate on purpose with
 * {@code ./gradlew testCivDebugUnitTest -Pghostmaps.golden.update=true}
 * and read the diff before committing.</p>
 */
public final class Golden {

    public interface Generator {
        String make() throws Exception;
    }

    private static final Locale SECOND_LOCALE = new Locale("tr", "TR");
    private static final String SECOND_ZONE = "Asia/Kathmandu";

    private Golden() {
    }

    /** Runs {@code g} under both machine settings and compares with {@code golden/<name>}. */
    public static void check(String name, Generator g) throws Exception {
        String first = runUnder(Locale.US, "UTC", g);
        String second = runUnder(SECOND_LOCALE, SECOND_ZONE, g);
        if (!first.equals(second))
            assertEquals(name + " depends on the device's language or time zone", first, second);
        compare(name, first);
    }

    private static String runUnder(Locale locale, String zone, Generator g) throws Exception {
        Locale oldLocale = Locale.getDefault();
        TimeZone oldZone = TimeZone.getDefault();
        try {
            Locale.setDefault(locale);
            TimeZone.setDefault(TimeZone.getTimeZone(zone));
            return g.make();
        } finally {
            Locale.setDefault(oldLocale);
            TimeZone.setDefault(oldZone);
        }
    }

    private static void compare(String name, String actual) throws IOException {
        if (Boolean.getBoolean("ghostmaps.golden.update")) {
            String dir = System.getProperty("ghostmaps.golden.dir");
            if (dir == null)
                fail("ghostmaps.golden.dir is not set");
            File f = new File(dir, name);
            if (!f.getParentFile().isDirectory() && !f.getParentFile().mkdirs())
                throw new IOException("Cannot create " + f.getParentFile());
            try (OutputStream out = new FileOutputStream(f)) {
                out.write(actual.getBytes(StandardCharsets.UTF_8));
            }
            return;
        }
        String expected = read("/golden/" + name);
        if (expected == null)
            fail("golden/" + name + " is missing; run with -Pghostmaps.golden.update=true");
        if (!expected.equals(actual))
            assertEquals("golden/" + name + " changed (first difference at line "
                    + firstDifferentLine(expected, actual) + ")", expected, actual);
    }

    private static int firstDifferentLine(String a, String b) {
        String[] x = a.split("\n", -1);
        String[] y = b.split("\n", -1);
        for (int i = 0; i < Math.min(x.length, y.length); i++)
            if (!x[i].equals(y[i]))
                return i + 1;
        return Math.min(x.length, y.length) + 1;
    }

    private static String read(String resource) throws IOException {
        try (InputStream in = Golden.class.getResourceAsStream(resource)) {
            if (in == null)
                return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0)
                out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    /**
     * Replaces random record IDs (UUIDs) with r1, r2 … in order of first
     * appearance, and a temporary folder with a fixed name, so dumps are
     * stable from run to run. One instance per golden file.
     */
    public static final class Normalizer {
        private static final Pattern UUID = Pattern.compile(
                "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
        private final Map<String, String> ids = new LinkedHashMap<>();
        private final Map<String, String> paths = new LinkedHashMap<>();

        /** Shows {@code dir}'s path (canonical and as given, plain and JSON-escaped) as {@code name}. */
        public Normalizer path(File dir, String name) {
            try {
                add(dir.getCanonicalPath(), name);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            add(dir.getAbsolutePath(), name);
            return this;
        }

        private void add(String path, String name) {
            paths.put(path, name);
            paths.put(path.replace("/", "\\/"), name); // as Android's JSON writes it
        }

        public String id(String id) {
            if (id == null)
                return "null";
            String n = ids.get(id);
            if (n == null) {
                n = "r" + (ids.size() + 1);
                ids.put(id, n);
            }
            return n;
        }

        public String apply(String text) {
            if (text == null)
                return "null";
            String t = text;
            for (Map.Entry<String, String> e : paths.entrySet())
                t = t.replace(e.getKey(), e.getValue());
            if (File.separatorChar == '\\') // Windows: show paths as on the device
                t = t.replace("\\\\", "\\/").replaceAll("\\\\(?!/)", "/");
            Matcher m = UUID.matcher(t);
            StringBuffer sb = new StringBuffer();
            while (m.find())
                m.appendReplacement(sb, id(m.group()));
            m.appendTail(sb);
            return sb.toString();
        }
    }
}
