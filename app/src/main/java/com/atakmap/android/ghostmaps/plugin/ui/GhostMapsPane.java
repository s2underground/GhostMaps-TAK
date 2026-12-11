package com.atakmap.android.ghostmaps.plugin.ui;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.atakmap.android.ghostmaps.plugin.R;
import com.atakmap.android.ghostmaps.plugin.atak.AtakNetwork;
import com.atakmap.android.ghostmaps.plugin.atak.DeviceClock;
import com.atakmap.android.ghostmaps.plugin.core.RepoEntry;
import com.atakmap.android.ghostmaps.plugin.core.Snapshot;
import com.atakmap.android.ghostmaps.plugin.core.app.Command;
import com.atakmap.android.ghostmaps.plugin.core.app.GhostMapsApp;
import com.atakmap.android.ghostmaps.plugin.core.app.GhostMapsText;
import com.atakmap.android.ghostmaps.plugin.core.app.Outcome;
import com.atakmap.android.ghostmaps.plugin.core.engine.GhostMapsEngine;
import com.atakmap.android.ghostmaps.plugin.core.port.RelativeTime;
import com.atakmap.android.ghostmaps.plugin.core.screen.Dialog;
import com.atakmap.android.ghostmaps.plugin.core.screen.FileRow;
import com.atakmap.android.ghostmaps.plugin.core.screen.FormValues;
import com.atakmap.android.ghostmaps.plugin.core.screen.Tabs;
import com.atakmap.android.ghostmaps.plugin.core.screen.Tone;
import com.atakmap.android.importexport.ImportExportMapComponent;
import com.atakmap.android.ipc.AtakBroadcast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The GhostMaps panel in ATAK: draws {@link GhostMapsApp}'s frames with
 * Android views, passes taps back to it, and carries out what it answers
 * (dialogs, menus, engine commands, flying the map). Every word and every
 * decision comes from the core; this class only picks views, colours and
 * pictures.
 */
public final class GhostMapsPane implements GhostMapsEngine.Listener {

    private final Context plugin;
    private final Context atak;
    private final GhostMapsEngine engine;
    private final Runnable onDiagnostics;
    private final GhostMapsApp app;
    private final View root;
    private final Button tabLatest;
    private final Button tabBrowse;
    private final Button tabInstalled;
    private final Button updateAll;
    private final ImageButton refresh;
    private final ImageButton filterClear;
    private final ProgressBar refreshProgress;
    private final EditText filter;
    private final TextView status;
    private final TextView breadcrumb;
    private final Adapter adapter = new Adapter();
    private final List<AlertDialog> dialogs = new ArrayList<>();

    private boolean disposed;

    // the pane's root has no parent view to inflate into
    @SuppressLint("InflateParams")
    public GhostMapsPane(Context pluginContext, Context atakContext, GhostMapsEngine engine,
            Runnable onDiagnostics) {
        this.plugin = pluginContext;
        this.atak = atakContext;
        this.engine = engine;
        this.onDiagnostics = onDiagnostics;
        this.app = new GhostMapsApp(DeviceClock.INSTANCE, new AtakNetwork(atakContext),
                new RelativeTime() {
                    @Override
                    public String ago(long epochMillis) {
                        return DateUtils.getRelativeTimeSpanString(epochMillis).toString();
                    }
                });
        root = LayoutInflater.from(pluginContext).inflate(R.layout.ghostmaps_pane, null);
        tabLatest = root.findViewById(R.id.tab_latest);
        tabBrowse = root.findViewById(R.id.tab_browse);
        tabInstalled = root.findViewById(R.id.tab_installed);
        updateAll = root.findViewById(R.id.update_all);
        refresh = root.findViewById(R.id.refresh);
        refreshProgress = root.findViewById(R.id.refresh_progress);
        filter = root.findViewById(R.id.filter);
        filterClear = root.findViewById(R.id.filter_clear);
        status = root.findViewById(R.id.status);
        breadcrumb = root.findViewById(R.id.breadcrumb);
        // what shows until the first frame
        tabLatest.setText(GhostMapsText.TAB_LATEST);
        tabBrowse.setText(GhostMapsText.TAB_BROWSE);
        tabInstalled.setText(GhostMapsText.TAB_INSTALLED);
        refresh.setContentDescription(GhostMapsText.REFRESH);
        filter.setHint(GhostMapsText.FILTER_HINT);
        filterClear.setContentDescription(GhostMapsText.CLEAR);
        updateAll.setText(GhostMapsText.UPDATE_ALL);
        ListView list = root.findViewById(R.id.list);
        list.setAdapter(adapter);
        wire(list);
        engine.addListener(this);
    }

    public View getView() {
        return root;
    }

    /** The panel became visible. */
    public void onShown() {
        engine.panelOpened();
    }

    public void dispose() {
        disposed = true;
        engine.removeListener(this);
        for (AlertDialog d : dialogs)
            if (d.isShowing())
                d.dismiss();
        dialogs.clear();
    }

    // ------------------------------------------------------------ engine events

    @Override
    public void onSnapshot(Snapshot s) {
        if (disposed)
            return;
        app.show(s);
        render();
    }

    @Override
    public void onInstallFinished(RepoEntry target, String error, boolean stillLoading) {
        // the plugin shows a toast; the rows already reflect the outcome
    }

    // ----------------------------------------------------------------- wiring

    private void tap(String action, View anchor) {
        carry(app.tap(action, new FormValues()), anchor);
    }

    private void wire(ListView list) {
        tabLatest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tap(GhostMapsApp.TAB + "LATEST", null);
            }
        });
        tabBrowse.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tap(GhostMapsApp.TAB + "BROWSE", null);
            }
        });
        tabInstalled.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tap(GhostMapsApp.TAB + "INSTALLED", null);
            }
        });
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tap(GhostMapsApp.REFRESH, null);
            }
        });
        refresh.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                tap(GhostMapsApp.DIAGNOSTICS, null);
                return true;
            }
        });
        updateAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tap(GhostMapsApp.UPDATE_ALL, null);
            }
        });
        breadcrumb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tap(GhostMapsApp.UP, null);
            }
        });
        filter.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                carry(app.tap(GhostMapsApp.FILTER,
                        new FormValues().put(GhostMapsApp.FILTER, s.toString())), null);
            }
        });
        filterClear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tap(GhostMapsApp.CLEAR, null);
            }
        });
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int pos, long id) {
                tap(adapter.getItem(pos).action, view);
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int pos, long id) {
                FileRow r = adapter.getItem(pos);
                if (r.menu.isEmpty())
                    return false;
                showMenu(r.menu, view);
                return true;
            }
        });
    }

    // ---------------------------------------------------------------- outcomes

    /** Does what the core answered, in {@link Outcome}'s order. */
    private void carry(Outcome o, View anchor) {
        if (disposed)
            return;
        if (o.toast != null)
            Toast.makeText(atak, o.toast, o.toastLong ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT)
                    .show();
        if (o.dialog != null)
            showDialog(o.dialog);
        if (!o.menu.isEmpty() && anchor != null)
            showMenu(o.menu, anchor);
        if (o.filter != null && !o.filter.equals(filter.getText().toString()))
            filter.setText(o.filter);
        if (o.command != null)
            run(o.command);
        if (o.flyTo != null)
            zoomTo(o.flyTo);
        if (o.diagnostics)
            onDiagnostics.run();
        if (o.redraw)
            render();
    }

    private void run(Command c) {
        switch (c.kind) {
            case INSTALL:
                engine.install(c.entry);
                break;
            case UPDATE_TO:
                engine.updateTo(c.entry);
                break;
            case UPDATE_ALL:
                engine.updateAll();
                break;
            case REPLACE_WITH:
                engine.replaceWith(c.recordId, c.entry);
                break;
            case RELOAD:
                engine.reload(c.recordId);
                break;
            case REMOVE:
                engine.remove(c.recordId);
                break;
            case FORGET:
                engine.forget(c.recordId);
                break;
            case CANCEL:
                engine.cancel(c.path);
                break;
            case REFRESH:
                engine.refresh();
                break;
        }
    }

    private void showMenu(final List<com.atakmap.android.ghostmaps.plugin.core.screen.Button> items,
            final View anchor) {
        PopupMenu menu = new PopupMenu(atak, anchor);
        Menu m = menu.getMenu();
        for (int i = 0; i < items.size(); i++)
            m.add(Menu.NONE, i, i, items.get(i).label);
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                tap(items.get(item.getItemId()).action, anchor);
                return true;
            }
        });
        menu.show();
    }

    private void showDialog(final Dialog d) {
        AlertDialog.Builder b = new AlertDialog.Builder(atak).setTitle(d.title);
        if (d.message != null)
            b.setMessage(d.message);
        if (d.positive != null)
            b.setPositiveButton(d.positive, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface di, int w) {
                    carry(app.choose(d, d.positiveAction, new FormValues()), null);
                }
            });
        if (d.negative != null)
            b.setNegativeButton(d.negative, null);
        show(b);
    }

    private void show(AlertDialog.Builder b) {
        if (disposed)
            return;
        final AlertDialog d = b.create();
        dialogs.add(d);
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface di) {
                dialogs.remove(d);
            }
        });
        d.show();
    }

    /** Same as tapping the file in the Overlay Manager: fly the map to it. */
    private static void zoomTo(String localPath) {
        Intent i = new Intent(ImportExportMapComponent.ZOOM_TO_FILE_ACTION);
        i.putExtra("filepath", localPath);
        AtakBroadcast.getInstance().sendBroadcast(i);
    }

    // ----------------------------------------------------------------- render

    private void render() {
        if (disposed)
            return;
        GhostMapsApp.Frame fr = app.frame();
        if (fr == null)
            return;
        styleTab(tabLatest, fr.tabs.tabs.get(0));
        styleTab(tabBrowse, fr.tabs.tabs.get(1));
        styleTab(tabInstalled, fr.tabs.tabs.get(2));

        refresh.setVisibility(fr.refreshing ? View.INVISIBLE : View.VISIBLE);
        refreshProgress.setVisibility(fr.refreshing ? View.VISIBLE : View.GONE);
        refresh.setContentDescription(fr.refreshDescription);
        updateAll.setVisibility(fr.updateAll != null ? View.VISIBLE : View.GONE);
        if (fr.updateAll != null)
            updateAll.setText(fr.updateAll.label);
        filterClear.setVisibility(fr.clear != null ? View.VISIBLE : View.GONE);

        breadcrumb.setVisibility(fr.breadcrumb != null ? View.VISIBLE : View.GONE);
        if (fr.breadcrumb != null) {
            breadcrumb.setText(fr.breadcrumb.label);
            breadcrumb.setCompoundDrawablesWithIntrinsicBounds(
                    plugin.getDrawable(icon(fr.breadcrumb.icon)), null, null, null);
            breadcrumb.setContentDescription(fr.breadcrumb.description);
        }
        status.setText(fr.status);
        adapter.setRows(fr.rows);
    }

    private void styleTab(Button b, Tabs.Tab t) {
        b.setText(t.label);
        b.setTextColor(color(t.attention ? R.color.tone_attention
                : t.selected ? R.color.heading_yellow : R.color.tab_inactive));
        b.setTypeface(null, t.selected ? Typeface.BOLD : Typeface.NORMAL);
        b.setSelected(t.selected);
        b.setContentDescription(t.description);
    }

    /** The picture for a core icon id. */
    private static int icon(String id) {
        if (id == null)
            return R.drawable.ic_layer;
        switch (id) {
            case "up":
                return R.drawable.ic_up;
            case "folder":
                return R.drawable.ic_folder;
            case "icon_set":
                return R.drawable.ic_iconset;
            case "layer_update":
                return R.drawable.ic_layer_update;
            case "layer_installed":
                return R.drawable.ic_layer_installed;
            default:
                return R.drawable.ic_layer;
        }
    }

    private int toneColor(Tone t) {
        switch (t) {
            case GREEN:
                return color(R.color.tone_good);
            case AMBER:
                return color(R.color.tone_attention);
            case RED:
                return color(R.color.tone_problem);
            case TEXT:
                return color(R.color.text_primary);
            case HEADING:
                return color(R.color.heading_yellow);
            default:
                return color(R.color.tone_normal);
        }
    }

    // ---------------------------------------------------------------- adapter

    private static final class Holder {
        ImageView icon;
        TextView title;
        TextView detail;
        TextView status;
        ProgressBar progress;
        Button action;
        Button action2;
    }

    private final class Adapter extends BaseAdapter {
        private List<FileRow> rows = Collections.emptyList();

        void setRows(List<FileRow> rows) {
            this.rows = rows;
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public FileRow getItem(int position) {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public int getItemViewType(int position) {
            return rows.get(position).kind == FileRow.Kind.SECTION ? 1 : 0;
        }

        @Override
        public boolean isEnabled(int position) {
            return rows.get(position).kind != FileRow.Kind.SECTION;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            FileRow r = rows.get(position);
            LayoutInflater inf = LayoutInflater.from(plugin);
            if (r.kind == FileRow.Kind.SECTION) {
                TextView t = convertView instanceof TextView ? (TextView) convertView
                        : (TextView) inf.inflate(R.layout.ghostmaps_section, parent, false);
                t.setText(r.title);
                return t;
            }
            Holder h;
            if (convertView == null || !(convertView.getTag() instanceof Holder)) {
                convertView = inf.inflate(R.layout.ghostmaps_row, parent, false);
                h = new Holder();
                h.icon = convertView.findViewById(R.id.row_icon);
                h.title = convertView.findViewById(R.id.row_title);
                h.detail = convertView.findViewById(R.id.row_detail);
                h.status = convertView.findViewById(R.id.row_status);
                h.progress = convertView.findViewById(R.id.row_progress);
                h.action = convertView.findViewById(R.id.row_action);
                h.action2 = convertView.findViewById(R.id.row_action2);
                convertView.setTag(h);
            } else {
                h = (Holder) convertView.getTag();
            }
            bind(h, r, convertView);
            return convertView;
        }
    }

    private void bind(Holder h, FileRow r, View rowView) {
        h.progress.setVisibility(View.GONE);
        h.status.setVisibility(View.GONE);
        h.action.setVisibility(View.GONE);
        h.action2.setVisibility(View.GONE);
        h.icon.setImageDrawable(plugin.getDrawable(icon(r.icon)));
        h.title.setText(r.title);
        h.detail.setText(r.detail);
        rowView.setContentDescription(r.description);
        if (r.status != null) {
            h.status.setVisibility(View.VISIBLE);
            h.status.setText(r.status);
            h.status.setTextColor(toneColor(r.statusTone));
        }
        if (r.progress != FileRow.NO_PROGRESS) {
            h.progress.setVisibility(View.VISIBLE);
            h.progress.setIndeterminate(r.progress == FileRow.INDETERMINATE);
            if (r.progress >= 0)
                h.progress.setProgress(r.progress);
        }
        if (r.primary != null)
            bindButton(h.action, r.primary);
        if (r.secondary != null)
            bindButton(h.action2, r.secondary);
    }

    private void bindButton(Button v, final com.atakmap.android.ghostmaps.plugin.core.screen.Button b) {
        v.setVisibility(View.VISIBLE);
        v.setText(b.label);
        v.setEnabled(b.enabled);
        v.setTextColor(color(!b.enabled ? R.color.button_text_disabled
                : b.kind == com.atakmap.android.ghostmaps.plugin.core.screen.Button.Kind.ATTENTION
                        ? R.color.tone_attention
                        : b.danger ? R.color.button_text_remove : R.color.text_primary));
        v.setContentDescription(b.description);
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                tap(b.action, null);
            }
        });
    }

    /** Color resource; Context.getColor needs API 23 and the plugin supports 21. */
    @SuppressWarnings("deprecation")
    private int color(int id) {
        return android.os.Build.VERSION.SDK_INT >= 23 ? plugin.getColor(id)
                : plugin.getResources().getColor(id);
    }
}
