package com.atakmap.android.ghostmaps.plugin.core.app;

import com.atakmap.android.ghostmaps.plugin.core.RepoEntry;
import com.atakmap.android.ghostmaps.plugin.core.Snapshot;
import com.atakmap.android.ghostmaps.plugin.core.app.RowBuilder.Tab;
import com.atakmap.android.ghostmaps.plugin.core.port.RelativeTime;
import com.atakmap.android.ghostmaps.plugin.core.screen.Button;
import com.atakmap.android.ghostmaps.plugin.core.screen.Dialog;
import com.atakmap.android.ghostmaps.plugin.core.screen.FileRow;
import com.atakmap.android.ghostmaps.plugin.core.screen.FormValues;
import com.atakmap.android.ghostmaps.plugin.core.screen.Tabs;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

/**
 * A text host for {@link GhostMapsApp}: draws its frames and carries out
 * its outcomes as text, with the ATAK pane's colour and icon choices
 * (colours read from the plugin's colors.xml). It writes exactly what core
 * refactor step 1 recorded from the old pane (PaneText), so the step 1
 * goldens prove the panel looks and acts the same.
 *
 * <p>Two things come from the device rather than from GhostMaps and are
 * placeholders: "N hours/days ago" past two hours (Android's DateUtils, in
 * the device's language), and the metered-network check (both answers are
 * recorded).</p>
 */
final class FrameText {

    /** The ATAK pane's icon for each core icon id. */
    private static final Map<String, String> ICONS = new HashMap<>();
    static {
        ICONS.put("up", "ic_up");
        ICONS.put("folder", "ic_folder");
        ICONS.put("icon_set", "ic_iconset");
        ICONS.put("layer", "ic_layer");
        ICONS.put("layer_update", "ic_layer_update");
        ICONS.put("layer_installed", "ic_layer_installed");
    }

    private final Colors colors;
    private final long now;

    FrameText(Colors colors, long now) {
        this.colors = colors;
        this.now = now;
    }

    /** An app showing {@code s} at that tab, folder and filter, with a fixed clock. */
    GhostMapsApp app(Snapshot s, Tab tab, String folder, String filter, boolean metered) {
        RelativeTime device = t -> {
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US);
            iso.setTimeZone(TimeZone.getTimeZone("UTC"));
            return "<device's relative time for " + iso.format(new Date(t)) + ">";
        };
        GhostMapsApp app = new GhostMapsApp(() -> now, () -> metered, device);
        app.show(s);
        app.goTo(tab, folder, filter);
        return app;
    }

    // ---------------------------------------------------------------- header

    /** Tabs, toolbar, breadcrumb and status line. */
    String header(GhostMapsApp.Frame fr) {
        StringBuilder sb = new StringBuilder("tabs: ");
        for (int i = 0; i < fr.tabs.tabs.size(); i++)
            sb.append(i == 0 ? "" : " | ").append(tab(fr.tabs.tabs.get(i)));
        sb.append('\n');
        sb.append("refresh: ").append(fr.refreshing ? "spinner" : "button")
                .append(" (\"").append(fr.refreshDescription).append("\")")
                .append("  update all: ")
                .append(fr.updateAll != null ? "shown \"" + fr.updateAll.label + "\"" : "hidden")
                .append('\n');
        sb.append("filter: \"").append(fr.filter).append("\" hint=\"").append(fr.filterHint)
                .append("\" clear=").append(fr.clear != null ? "shown \"" + fr.clear.label + "\"" : "hidden")
                .append('\n');
        if (fr.breadcrumb != null)
            sb.append("breadcrumb: [").append(ICONS.get(fr.breadcrumb.icon)).append("] \"")
                    .append(fr.breadcrumb.label).append("\" desc=\"").append(fr.breadcrumb.description)
                    .append("\"\n");
        else
            sb.append("breadcrumb: hidden\n");
        sb.append("status:\n");
        for (String line : fr.status.split("\n", -1))
            sb.append("  | ").append(line).append('\n');
        return sb.toString();
    }

    private String tab(Tabs.Tab t) {
        String color = t.attention ? "tone_attention" : t.selected ? "heading_yellow" : "tab_inactive";
        return "\"" + t.label + "\" " + colors.color(color)
                + (t.selected ? " bold selected desc=\"" + t.description + "\"" : "");
    }

    // ------------------------------------------------------------------ rows

    String row(FileRow r) {
        switch (r.kind) {
            case SECTION:
                return "[section] " + r.title + "\n";
            case UP:
            case FOLDER:
                return "[" + ICONS.get(r.icon) + "] " + r.title + " / " + r.detail + "  desc=\""
                        + r.description + "\"\n";
            default:
                break;
        }
        StringBuilder sb = new StringBuilder();
        sb.append('[').append(ICONS.get(r.icon)).append("] ").append(r.title).append('\n');
        sb.append("    detail: ").append(r.detail).append('\n');
        if (r.status != null)
            sb.append("    status: ").append(r.status).append(' ').append(toneColor(r)).append('\n');
        if (r.progress != FileRow.NO_PROGRESS)
            sb.append("    progress: ")
                    .append(r.progress == FileRow.INDETERMINATE ? "indeterminate" : r.progress + "%")
                    .append('\n');
        if (r.primary != null)
            sb.append("    button: \"").append(r.primary.label).append("\" ")
                    .append(colors.color(buttonColor(r.primary)))
                    .append(r.primary.enabled ? "" : " disabled").append(" desc=\"")
                    .append(r.primary.description).append("\"\n");
        if (r.secondary != null)
            sb.append("    button 2: \"").append(r.secondary.label).append("\" ")
                    .append(colors.color(buttonColor(r.secondary))).append(" desc=\"")
                    .append(r.secondary.description).append("\"\n");
        if (!r.menu.isEmpty())
            sb.append("    menu: ").append(labels(r.menu)).append('\n');
        sb.append("    desc: \"").append(r.description).append("\"\n");
        return sb.toString();
    }

    private String toneColor(FileRow r) {
        switch (r.statusTone) {
            case GREEN:
                return colors.color("tone_good");
            case AMBER:
                return colors.color("tone_attention");
            case RED:
                return colors.color("tone_problem");
            default:
                return colors.color("tone_normal");
        }
    }

    private static String buttonColor(Button b) {
        return !b.enabled ? "button_text_disabled"
                : b.kind == Button.Kind.ATTENTION ? "tone_attention"
                : b.danger ? "button_text_remove" : "text_primary";
    }

    private static List<String> labels(List<Button> bs) {
        List<String> l = new ArrayList<>();
        for (Button b : bs)
            l.add(b.label);
        return l;
    }

    // --------------------------------------------------------------- actions

    /** Tapping the row. */
    String tap(GhostMapsApp app, FileRow r) {
        String before = app.folder();
        return outcome(app, app.tap(r.action, new FormValues()), before);
    }

    /** Long-press: the menu, or nothing when it's empty. */
    static String longPress(FileRow r) {
        return r.menu.isEmpty() ? "nothing" : "menu " + labels(r.menu);
    }

    /** The row's buttons and menu items by action name (primary, then button 2, then the menu). */
    static Map<String, String> actions(FileRow r) {
        Map<String, String> all = new LinkedHashMap<>();
        List<Button> bs = new ArrayList<>();
        if (r.primary != null)
            bs.add(r.primary);
        if (r.secondary != null)
            bs.add(r.secondary);
        bs.addAll(r.menu);
        for (Button b : bs) {
            String verb = b.action.substring(0, b.action.indexOf(':'));
            if (!all.containsKey(verb))
                all.put(verb, b.action);
        }
        return all;
    }

    /** A button or menu item. */
    String press(GhostMapsApp app, String action) {
        String before = app.folder();
        return outcome(app, app.tap(action, new FormValues()), before);
    }

    /** The "Update all" button. */
    String updateAll(GhostMapsApp app) {
        app.frame();
        return outcome(app, app.tap(GhostMapsApp.UPDATE_ALL, new FormValues()), app.folder());
    }

    private String outcome(GhostMapsApp app, Outcome o, String folderBefore) {
        if (o.dialog != null)
            return dialog(app, o.dialog);
        if (o.command != null)
            return "engine." + o.command;
        if (o.flyTo != null)
            return "zoom the map to " + o.flyTo;
        if (!o.menu.isEmpty())
            return "menu " + labels(o.menu);
        if (o.redraw)
            return app.folder().equals(folderBefore) ? "redraw"
                    : "go to folder \"" + app.folder() + "\"";
        return "nothing";
    }

    /** The dialog and, after its positive button, what happens. */
    private String dialog(GhostMapsApp app, Dialog d) {
        String then = outcome(app, app.choose(d, d.positiveAction, new FormValues()), app.folder());
        StringBuilder sb = new StringBuilder();
        sb.append("dialog \"").append(d.title).append("\"\n");
        for (String line : d.message.split("\n", -1))
            sb.append("  | ").append(line).append('\n');
        sb.append("  [").append(d.positive).append("] [").append(d.negative).append("]\n");
        sb.append("  ").append(d.positive).append(" ->");
        if (then.contains("\n")) {
            sb.append('\n');
            for (String line : then.split("\n"))
                sb.append("    ").append(line).append('\n');
            sb.setLength(sb.length() - 1);
        } else {
            sb.append(' ').append(then);
        }
        return sb.toString();
    }

    // ---------------------------------------------------------- notifications

    static String toast(Outcome o) {
        return "toast " + (o.toastLong ? "long" : "short") + ": " + o.toast;
    }

    static String installToast(RepoEntry target, String error, boolean stillLoading) {
        return toast(GhostMapsApp.installFinished(target, error, stillLoading));
    }

    static String diagnosticsToast(String reportPath, String error) {
        return toast(GhostMapsApp.diagnosticsWritten(reportPath, error));
    }

    // ---------------------------------------------------------------- colours

    /** The ATAK pane's colours, from the plugin's colors.xml. */
    static final class Colors {
        private final Map<String, String> colors = new HashMap<>();

        static Colors load() throws Exception {
            String dir = System.getProperty("ghostmaps.res.dir", "src/main/res/values");
            Colors r = new Colors();
            NodeList cs = parse(new File(dir, "colors.xml")).getElementsByTagName("color");
            for (int i = 0; i < cs.getLength(); i++) {
                Element e = (Element) cs.item(i);
                r.colors.put(e.getAttribute("name"), e.getTextContent().trim());
            }
            return r;
        }

        /** XML with DTDs and external entities refused (Fortify-safe). */
        private static Document parse(File f) throws Exception {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
            dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            dbf.setXIncludeAware(false);
            dbf.setExpandEntityReferences(false);
            DocumentBuilder db = dbf.newDocumentBuilder();
            return db.parse(f);
        }

        String color(String name) {
            String c = colors.get(name);
            if (c == null)
                throw new IllegalArgumentException("no color " + name);
            return name + "(" + c + ")";
        }
    }
}
