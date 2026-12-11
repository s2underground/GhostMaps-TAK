package com.atakmap.android.ghostmaps.plugin.ui;

import com.atakmap.android.ghostmaps.plugin.core.Catalog;
import com.atakmap.android.ghostmaps.plugin.core.FileKind;
import com.atakmap.android.ghostmaps.plugin.core.Formats;
import com.atakmap.android.ghostmaps.plugin.core.RepoEntry;
import com.atakmap.android.ghostmaps.plugin.core.UpdatePlanner;
import com.atakmap.android.ghostmaps.plugin.engine.Snapshot;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

/**
 * Everything the GhostMaps panel shows and does, as text: a line-by-line
 * transcription of {@link GhostMapsPane}'s text and decision rules (header,
 * status line, row text, colours, icons, buttons, menus, taps and dialogs),
 * reading the plugin's real strings.xml and colors.xml. Android can't run in
 * a plain JVM test, so this is how core refactor step 1 records what users
 * see today; step 4 moves these rules into the core, and the core must
 * reproduce the same golden text.
 *
 * <p>Two things come from the device rather than from GhostMaps and are
 * shown as placeholders: "N hours/days ago" past two hours (Android's
 * DateUtils, in the device's language), and the metered-network check
 * (both answers are recorded).</p>
 */
final class PaneText {

    private final Res res;
    private final long now;

    PaneText(Res res, long now) {
        this.res = res;
        this.now = now;
    }

    // ---------------------------------------------------------------- header

    /** Tabs, toolbar, breadcrumb and status line, as {@code GhostMapsPane.render()} sets them. */
    String header(Snapshot s, RowBuilder.Tab tab, String folderIn, String filterText) {
        Catalog c = s.catalog();
        String folder = RowBuilder.existingFolder(c, folderIn);
        String f = filterText.trim();
        List<RowBuilder.Row> rows = RowBuilder.build(s, tab, folder, f);
        StringBuilder sb = new StringBuilder();
        sb.append("tabs: ")
                .append(tabText(tab == RowBuilder.Tab.LATEST, false, res.s("tab_latest"))).append(" | ")
                .append(tabText(tab == RowBuilder.Tab.BROWSE, false, res.s("tab_browse"))).append(" | ");
        String installed = s.records.isEmpty() ? res.s("tab_installed")
                : res.s("tab_installed_n", s.records.size());
        sb.append(tabText(tab == RowBuilder.Tab.INSTALLED, s.updateCount > 0, installed)).append('\n');
        sb.append("refresh: ").append(s.refreshing ? "spinner" : "button")
                .append(" (\"").append(res.s("refresh")).append("\")")
                .append("  update all: ")
                .append(s.updateCount > 0 && tab != RowBuilder.Tab.BROWSE ? "shown \"" + res.s("update_all") + "\""
                        : "hidden")
                .append('\n');
        sb.append("filter: \"").append(filterText).append("\" hint=\"").append(res.s("filter_hint"))
                .append("\" clear=").append(filterText.length() > 0 ? "shown \"" + res.s("clear") + "\"" : "hidden")
                .append('\n');
        boolean crumb = tab == RowBuilder.Tab.BROWSE && f.isEmpty() && !folder.isEmpty();
        if (crumb)
            sb.append("breadcrumb: [ic_up] \"").append(Formats.folder(folder)).append("\" desc=\"")
                    .append(res.s("up")).append(": ").append(Formats.folder(folder)).append("\"\n");
        else
            sb.append("breadcrumb: hidden\n");
        sb.append("status:\n");
        for (String line : statusText(s, tab, f, rows.isEmpty()).split("\n", -1))
            sb.append("  | ").append(line).append('\n');
        return sb.toString();
    }

    private String tabText(boolean active, boolean attention, String label) {
        String color = attention ? "tone_attention" : active ? "heading_yellow" : "tab_inactive";
        return "\"" + label + "\" " + res.color(color) + (active ? " bold selected desc=\""
                + res.s("tab_selected", label) + "\"" : "");
    }

    private String statusText(Snapshot s, RowBuilder.Tab tab, String f, boolean empty) {
        StringBuilder sb = new StringBuilder();
        if (s.listing == null) {
            sb.append(s.listingError != null && !s.refreshing ? s.listingError
                    : res.s("status_loading"));
        } else if (s.listing.notice != null) {
            sb.append(res.s("status_saved", ago(s.listing.checkedAt), s.listing.notice));
        } else {
            int n = s.listing.catalog.size();
            sb.append(res.q("status_checked", n, n, ago(s.listing.checkedAt)));
        }
        if (s.listing != null && s.listing.truncated)
            sb.append('\n').append(res.s("status_truncated"));
        if (tab == RowBuilder.Tab.INSTALLED) {
            sb.append('\n');
            if (s.records.isEmpty())
                sb.append(res.s("status_nothing_installed"));
            else if (s.updateCount > 0)
                sb.append(res.q("status_updates", s.updateCount, s.updateCount));
            else if (s.listing != null)
                sb.append(res.s("status_up_to_date"));
        } else if (s.updateCount > 0 && tab == RowBuilder.Tab.LATEST) {
            sb.append('\n').append(res.q("status_updates", s.updateCount, s.updateCount));
        }
        if (empty && !f.isEmpty())
            sb.append('\n').append(res.s("status_no_match", f));
        return sb.toString();
    }

    String ago(long t) {
        if (t <= 0)
            return "?";
        long min = (now - t) / 60000;
        if (min < 1)
            return res.s("just_now");
        if (min < 120)
            return res.s("minutes_ago", (int) min);
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US);
        iso.setTimeZone(TimeZone.getTimeZone("UTC"));
        return "<device's relative time for " + iso.format(new Date(t)) + ">";
    }

    // ------------------------------------------------------------------ rows

    /** One row as {@code GhostMapsPane.bind()} draws it. */
    String row(RowBuilder.Row r, RowBuilder.Tab tab) {
        StringBuilder sb = new StringBuilder();
        switch (r.type) {
            case SECTION:
                return "[section] " + res.s(r.section == RowBuilder.Section.ICON_SETS
                        ? "section_icon_sets" : "section_map_layers") + "\n";
            case UP: {
                String parent = r.folder.contains("/")
                        ? r.folder.substring(0, r.folder.lastIndexOf('/')) : "";
                return "[ic_up] " + (parent.isEmpty() ? res.s("all_folders") : Formats.folderName(parent))
                        + " / " + res.s("up") + "  desc=\"" + res.s("up") + "\"\n";
            }
            case FOLDER: {
                String detail = res.q("files_count", r.count, r.count);
                return "[ic_folder] " + Formats.folderName(r.folder) + " / " + detail + "  desc=\""
                        + Formats.folderName(r.folder) + ", " + detail + "\"\n";
            }
            default:
                break;
        }
        boolean entryRowInFile = r.type == RowBuilder.RowType.ENTRY && tab == RowBuilder.Tab.BROWSE;
        String title = entryRowInFile ? Formats.fileName(r.entry.fileName()) : r.entry.name().getProduct();
        String detail = detailLine(r);
        String st = statusLabel(r);
        sb.append('[').append(icon(r)).append("] ").append(title).append('\n');
        sb.append("    detail: ").append(detail).append('\n');
        if (!st.isEmpty())
            sb.append("    status: ").append(st).append(' ').append(toneColor(r.tone)).append('\n');
        if (r.progress != -1)
            sb.append("    progress: ").append(r.progress == -2 ? "indeterminate" : r.progress + "%").append('\n');
        if (r.primary != RowBuilder.Action.NONE) {
            String label = r.primary == RowBuilder.Action.CANCEL && !r.primaryEnabled
                    ? res.s("act_installing") : actionLabel(r.primary, false);
            String color = !r.primaryEnabled ? "button_text_disabled"
                    : r.primary == RowBuilder.Action.UPDATE ? "tone_attention"
                    : r.primary == RowBuilder.Action.REMOVE ? "button_text_remove" : "text_primary";
            sb.append("    button: \"").append(label).append("\" ").append(res.color(color))
                    .append(r.primaryEnabled ? "" : " disabled").append(" desc=\"").append(label).append(": ")
                    .append(title).append("\"\n");
        }
        if (r.secondary != RowBuilder.Action.NONE) {
            String label2 = actionLabel(r.secondary, false);
            String color = r.secondary == RowBuilder.Action.REMOVE ? "button_text_remove" : "text_primary";
            sb.append("    button 2: \"").append(label2).append("\" ").append(res.color(color))
                    .append(" desc=\"").append(label2).append(": ").append(title).append("\"\n");
        }
        if (!r.menu.isEmpty()) {
            List<String> labels = new ArrayList<>();
            for (RowBuilder.Action a : r.menu)
                labels.add(actionLabel(a, true));
            sb.append("    menu: ").append(labels).append('\n');
        }
        sb.append("    desc: \"").append(title).append(". ").append(detail)
                .append(st.isEmpty() ? "" : ". " + st).append("\"\n");
        return sb.toString();
    }

    private String icon(RowBuilder.Row r) {
        if (r.isIconSet())
            return "ic_iconset";
        if (r.tone == RowBuilder.Tone.ATTENTION || r.tone == RowBuilder.Tone.PROBLEM)
            return r.record != null ? "ic_layer_update" : "ic_layer";
        if (r.record != null && r.record.presence == Snapshot.Presence.ACTIVE)
            return "ic_layer_installed";
        return "ic_layer";
    }

    String actionLabel(RowBuilder.Action a, boolean inMenu) {
        switch (a) {
            case INSTALL:
                return res.s("act_install");
            case UPDATE:
                return res.s("act_update");
            case RETRY:
                return res.s("act_retry");
            case CANCEL:
                return res.s("act_cancel");
            case VIEW:
                return res.s(inMenu ? "act_view_long" : "act_view");
            case RELOAD:
                return res.s("act_reload");
            case ADD_ICONS:
                return res.s("act_add_icons");
            case REPLACE:
                return res.s("act_replace");
            case REMOVE:
                return res.s("act_remove");
            case FORGET:
                return res.s("act_forget");
            case DISMISS:
                return res.s("act_dismiss");
            default:
                return "";
        }
    }

    String statusLabel(RowBuilder.Row r) {
        String arg = r.statusArg == null ? "" : r.statusArg;
        switch (r.status) {
            case ON_MAP:
                return res.s("st_on_map");
            case ICONS_INSTALLED:
                return res.s("st_icons_installed");
            case LOADING:
                return res.s("st_loading");
            case NOT_LOADED:
                return res.s("st_not_loaded");
            case ICONS_ADDING:
                return res.s("st_icons_adding");
            case ICONS_NOT_ADDED:
                return res.s("st_icons_not_added");
            case REMOVING:
                return res.s("st_removing");
            case UPDATE_NEWER:
                return res.s(r.type == RowBuilder.RowType.RECORD ? "st_update_newer_target" : "st_update_newer",
                        arg);
            case UPDATE_CHANGED:
                return res.s("st_update_changed");
            case SUPERSEDED:
                return res.s("st_superseded", arg);
            case GONE:
                return r.suggestion != null ? res.s("st_gone_suggestion", arg) : res.s("st_gone");
            case UNMANAGED:
                return res.s("st_unmanaged");
            case OTHER_VERSION_INSTALLED:
                return res.s("st_other_version", arg);
            case ALSO_ELSEWHERE:
                return res.s("st_also_elsewhere");
            case QUEUED:
                return res.s("st_queued");
            case DOWNLOADING:
                return res.s("st_downloading", arg);
            case INSTALLING:
                return res.s("st_installing");
            case WAITING:
                return res.s("st_waiting");
            case FAILED:
                return res.s("st_failed", arg);
            default:
                return "";
        }
    }

    private String toneColor(RowBuilder.Tone t) {
        switch (t) {
            case GOOD:
                return res.color("tone_good");
            case ATTENTION:
                return res.color("tone_attention");
            case PROBLEM:
                return res.color("tone_problem");
            default:
                return res.color("tone_normal");
        }
    }

    private String detailLine(RowBuilder.Row r) {
        RepoEntry e = r.entry;
        List<String> parts = new ArrayList<>();
        if (e.kind() == FileKind.ICON_SET)
            parts.add(res.s("kind_icon_set"));
        String when = Formats.version(e.name());
        parts.add(when.isEmpty() ? res.s("undated") : when);
        parts.add(Formats.size(e.size()));
        if (r.count > 1)
            parts.add(res.q("detail_versions", r.count, r.count));
        if (r.showFolder)
            parts.add(Formats.folderName(e.folder()));
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isEmpty())
                continue;
            if (sb.length() > 0)
                sb.append(" · ");
            sb.append(p);
        }
        return sb.toString();
    }

    // --------------------------------------------------------------- actions

    /** What tapping the row does ({@code onRowTapped}). */
    String tap(RowBuilder.Row r, Snapshot s, String folder, boolean metered) {
        switch (r.type) {
            case UP: {
                int i = folder.lastIndexOf('/');
                return "go to folder \"" + (i < 0 ? "" : folder.substring(0, i)) + "\"";
            }
            case FOLDER:
                return "go to folder \"" + r.folder + "\"";
            case SECTION:
                return "nothing";
            default:
                break;
        }
        if (r.primaryEnabled && r.primary != RowBuilder.Action.NONE
                && r.primary != RowBuilder.Action.REMOVE && r.primary != RowBuilder.Action.FORGET)
            return perform(r, r.primary, s, metered);
        if (!r.menu.isEmpty())
            return longPress(r);
        return "nothing";
    }

    /** Long-press: the menu, or nothing when it's empty. */
    String longPress(RowBuilder.Row r) {
        if (r.menu.isEmpty())
            return "nothing";
        List<String> labels = new ArrayList<>();
        for (RowBuilder.Action a : r.menu)
            labels.add(actionLabel(a, true));
        return "menu " + labels;
    }

    /** {@code GhostMapsPane.perform}: the dialogs shown and the engine call each button makes. */
    String perform(RowBuilder.Row r, RowBuilder.Action a, Snapshot s, boolean metered) {
        String recordId = r.record != null ? r.record.record.id() : null;
        switch (a) {
            case INSTALL:
                return confirmInstall(r.entry, s, metered);
            case RETRY:
                return "engine.install(" + (r.job != null ? r.job.target : r.entry).path() + ")";
            case UPDATE: {
                RepoEntry target = updateTarget(r);
                if (target == null)
                    return "nothing";
                return confirmSize(target, metered, "engine.updateTo(" + target.path() + ")");
            }
            case CANCEL:
            case DISMISS:
                return cancel(r);
            case VIEW:
                return r.record != null ? "zoom the map to " + r.record.record.localPath() : "nothing";
            case RELOAD:
            case ADD_ICONS:
                return recordId != null ? "engine.reload(" + recordId + ")" : "nothing";
            case REPLACE:
                return confirmReplace(r, metered);
            case REMOVE:
                return confirmRemove(r);
            case FORGET:
                return confirmForget(r);
            default:
                return "nothing";
        }
    }

    private static String versionedName(RepoEntry e) {
        String v = Formats.version(e.name());
        return v.isEmpty() ? e.name().getProduct() : e.name().getProduct() + " (" + v + ")";
    }

    private static RepoEntry updateTarget(RowBuilder.Row r) {
        if (r.type == RowBuilder.RowType.ENTRY)
            return r.entry;
        UpdatePlanner.Status st = r.record.status;
        return st != null && st.target != null ? st.target : r.entry;
    }

    private String cancel(RowBuilder.Row r) {
        Snapshot.JobView j = r.job;
        if (j == null)
            return "nothing";
        if (j.phase != Snapshot.JobPhase.DOWNLOADING)
            return "engine.cancel(" + j.target.path() + ")";
        return dialog(res.s("dlg_stop_title", j.target.fileName()), res.s("dlg_stop_msg"),
                res.s("dlg_stop"), "engine.cancel(" + j.target.path() + ")", res.s("dlg_keep"));
    }

    private String confirmInstall(RepoEntry e, Snapshot s, boolean metered) {
        List<String> elsewhere = s == null || e.kind() != FileKind.MAP_LAYER
                ? Collections.<String>emptyList() : s.otherSources.matching(e);
        String install = "engine.install(" + e.path() + ")";
        if (elsewhere.isEmpty())
            return confirmSize(e, metered, install);
        StringBuilder where = new StringBuilder();
        for (String p : elsewhere.subList(0, Math.min(3, elsewhere.size()))) {
            if (where.length() > 0)
                where.append('\n');
            int i = p.indexOf("/atak/");
            where.append(i >= 0 ? p.substring(i + 1) : p);
        }
        return dialog(res.s("dlg_elsewhere_title"),
                res.s("dlg_elsewhere_msg", e.name().getProduct(), where.toString()),
                res.s("dlg_install_anyway"), confirmSize(e, metered, install), res.s("dlg_cancel"));
    }

    private String confirmSize(RepoEntry e, boolean metered, String go) {
        long size = e.size();
        if (size < GhostMapsPane.CONFIRM_BYTES && !(metered && size >= GhostMapsPane.CONFIRM_BYTES_METERED))
            return go;
        String msg = res.s("dlg_big_msg", e.fileName(), Formats.size(size));
        if (metered)
            msg += "\n\n" + res.s("dlg_metered");
        return dialog(res.s("dlg_big_title", Formats.size(size)), msg, res.s("dlg_download"), go,
                res.s("dlg_cancel"));
    }

    /** The "Update all" button. */
    String updateAll(Snapshot s, boolean metered) {
        long total = 0;
        Set<String> seen = new HashSet<>();
        for (Snapshot.RecordView v : s.records)
            if (v.hasUpdate() && seen.add(v.status.target.path()))
                total += Math.max(0, v.status.target.size());
        if (seen.isEmpty())
            return "nothing";
        String msg = res.s("dlg_update_all_msg", Formats.size(total));
        if (metered)
            msg += "\n\n" + res.s("dlg_metered");
        return dialog(res.q("dlg_update_all_title", seen.size(), seen.size()), msg, res.s("dlg_download"),
                "engine.updateAll()", res.s("dlg_cancel"));
    }

    private String confirmRemove(RowBuilder.Row r) {
        if (r.record == null)
            return "nothing";
        boolean icons = r.record.record.kind() == FileKind.ICON_SET;
        return dialog(res.s("dlg_remove_title", versionedName(r.record.record.asEntry())),
                res.s(icons ? "dlg_remove_icons_msg" : "dlg_remove_map_msg"), res.s("act_remove"),
                "engine.remove(" + r.record.record.id() + ")", res.s("dlg_cancel"));
    }

    private String confirmForget(RowBuilder.Row r) {
        if (r.record == null)
            return "nothing";
        return dialog(res.s("dlg_forget_title", r.record.record.asEntry().fileName()),
                res.s("dlg_forget_msg", r.record.record.localPath()), res.s("dlg_forget"),
                "engine.forget(" + r.record.record.id() + ")", res.s("dlg_cancel"));
    }

    private String confirmReplace(RowBuilder.Row r, boolean metered) {
        if (r.record == null || r.suggestion == null)
            return "nothing";
        RepoEntry suggestion = r.suggestion;
        return dialog(res.s("dlg_replace_title"),
                res.s("dlg_replace_msg", r.record.record.repoPath(), suggestion.fileName(),
                        Formats.folder(suggestion.folder())),
                res.s("dlg_replace"), confirmSize(suggestion, metered,
                        "engine.replaceWith(" + r.record.record.id() + ", " + suggestion.path() + ")"),
                res.s("dlg_cancel"));
    }

    private static String dialog(String title, String msg, String yes, String then, String no) {
        StringBuilder sb = new StringBuilder();
        sb.append("dialog \"").append(title).append("\"\n");
        for (String line : msg.split("\n", -1))
            sb.append("  | ").append(line).append('\n');
        sb.append("  [").append(yes).append("] [").append(no).append("]\n");
        sb.append("  ").append(yes).append(" ->");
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

    /** {@code GhostMapsPlugin}'s toast when an install finishes. */
    String installToast(RepoEntry target, String error, boolean stillLoading) {
        String name = target.name().getProduct();
        String msg = error != null ? res.s("toast_failed", name, error)
                : stillLoading ? res.s("toast_still_loading", name) : res.s("toast_installed", name);
        return "toast " + (error == null ? "short" : "long") + ": " + msg;
    }

    /** {@code GhostMapsPlugin}'s toast after a long-press on refresh wrote the troubleshooting report. */
    String diagnosticsToast(String reportPath, String error) {
        return "toast long: " + (error == null ? res.s("diag_saved", reportPath) : res.s("diag_failed", error));
    }

    // ------------------------------------------------------------- resources

    /** The plugin's English strings and colours, read as Android's resource compiler reads them. */
    static final class Res {
        private final Map<String, String> strings = new HashMap<>();
        private final Map<String, Map<String, String>> plurals = new HashMap<>();
        private final Map<String, String> colors = new HashMap<>();

        static Res load() throws Exception {
            String dir = System.getProperty("ghostmaps.res.dir", "src/main/res/values");
            Res r = new Res();
            Document strings = parse(new File(dir, "strings.xml"));
            NodeList ss = strings.getElementsByTagName("string");
            for (int i = 0; i < ss.getLength(); i++) {
                Element e = (Element) ss.item(i);
                r.strings.put(e.getAttribute("name"), unescape(e.getTextContent()));
            }
            NodeList ps = strings.getElementsByTagName("plurals");
            for (int i = 0; i < ps.getLength(); i++) {
                Element p = (Element) ps.item(i);
                Map<String, String> q = new HashMap<>();
                NodeList items = p.getElementsByTagName("item");
                for (int j = 0; j < items.getLength(); j++) {
                    Element it = (Element) items.item(j);
                    q.put(it.getAttribute("quantity"), unescape(it.getTextContent()));
                }
                r.plurals.put(p.getAttribute("name"), q);
            }
            Document colors = parse(new File(dir, "colors.xml"));
            NodeList cs = colors.getElementsByTagName("color");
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

        /** Android resource string rules: collapse whitespace, trim, then \n \t \' \" \\ \\uXXXX. */
        static String unescape(String raw) {
            StringBuilder sb = new StringBuilder();
            boolean space = false;
            for (int i = 0; i < raw.length(); i++) {
                char ch = raw.charAt(i);
                if (Character.isWhitespace(ch)) {
                    space = true;
                    continue;
                }
                if (space && sb.length() > 0)
                    sb.append(' ');
                space = false;
                if (ch == '\\' && i + 1 < raw.length()) {
                    char n = raw.charAt(++i);
                    switch (n) {
                        case 'n':
                            sb.append('\n');
                            break;
                        case 't':
                            sb.append('\t');
                            break;
                        case 'u':
                            sb.append((char) Integer.parseInt(raw.substring(i + 1, i + 5), 16));
                            i += 4;
                            break;
                        default:
                            sb.append(n);
                    }
                    continue;
                }
                sb.append(ch);
            }
            return sb.toString();
        }

        String s(String name, Object... args) {
            String t = strings.get(name);
            if (t == null)
                throw new IllegalArgumentException("no string " + name);
            return args.length == 0 ? t : String.format(Locale.US, t, args);
        }

        /** English plural rules: "one" for 1, otherwise "other". */
        String q(String name, int n, Object... args) {
            Map<String, String> p = plurals.get(name);
            if (p == null)
                throw new IllegalArgumentException("no plurals " + name);
            String t = p.get(n == 1 ? "one" : "other");
            return String.format(Locale.US, t, args);
        }

        String color(String name) {
            String c = colors.get(name);
            if (c == null)
                throw new IllegalArgumentException("no color " + name);
            return name + "(" + c + ")";
        }
    }
}
