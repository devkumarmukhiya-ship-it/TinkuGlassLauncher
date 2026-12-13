package com.tinku.glasslauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Home screen ma kunai pani Android widget (Google, weather, calendar ...) thapne. Ek widget. */
public class CustomWidget {
    public static final int REQ_BIND = 7311;
    public static final int REQ_CONFIG = 7312;
    private static final int HOST_ID = 1024;

    private final Activity act;
    private final FrameLayout root;
    private final SharedPreferences prefs;
    private final View anchor;
    private final AppWidgetManager awm;
    private final AppWidgetHost host;
    private AppWidgetHostView view;
    private int pendingId = -1;

    /** @param anchor yo view pachi (tala) widget rakhine, taki lock screen / overlay mathi rahun */
    public CustomWidget(Activity a, FrameLayout r, SharedPreferences p, View anchor) {
        act = a;
        root = r;
        prefs = p;
        this.anchor = anchor;
        awm = AppWidgetManager.getInstance(a);
        host = new AppWidgetHost(a.getApplicationContext(), HOST_ID);
    }

    public boolean has() {
        return view != null;
    }

    public View getView() {
        return view;
    }

    public void start() {
        try {
            host.startListening();
        } catch (Throwable t) {
            // widget host chalena
        }
    }

    public void stop() {
        try {
            host.stopListening();
        } catch (Throwable t) {
            // already stopped
        }
    }

    /** Saved widget lai feri dekhaune (app khulda) */
    public void restore() {
        int id = prefs.getInt("cw_id", -1);
        if (id >= 0 && view == null) show(id);
    }

    public void remove() {
        int id = prefs.getInt("cw_id", -1);
        if (view != null) root.removeView(view);
        view = null;
        if (id >= 0) {
            try {
                host.deleteAppWidgetId(id);
            } catch (Throwable t) {
                // already gone
            }
        }
        prefs.edit().remove("cw_id").apply();
    }

    // ---------- picker ----------
    public void pick() {
        final List<AppWidgetProviderInfo> all = new ArrayList<AppWidgetProviderInfo>();
        try {
            all.addAll(awm.getInstalledProviders());
        } catch (Throwable t) {
            // empty
        }
        if (all.isEmpty()) {
            Toast.makeText(act, "No widgets found on this phone", Toast.LENGTH_SHORT).show();
            return;
        }
        final PackageManager pm = act.getPackageManager();
        final java.util.Map<AppWidgetProviderInfo, String> names =
            new java.util.HashMap<AppWidgetProviderInfo, String>();
        for (AppWidgetProviderInfo i : all) {
            String app = i.provider.getPackageName();
            try {
                app = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(app, 0)));
            } catch (Throwable t) {
                // package ko naam nai
            }
            String lbl = "";
            try {
                lbl = i.loadLabel(pm);
            } catch (Throwable t) {
                lbl = i.provider.getShortClassName();
            }
            names.put(i, app + " \u00b7 " + lbl);
        }
        Collections.sort(all, new Comparator<AppWidgetProviderInfo>() {
            @Override
            public int compare(AppWidgetProviderInfo a, AppWidgetProviderInfo b) {
                return names.get(a).compareToIgnoreCase(names.get(b));
            }
        });
        String[] items = new String[all.size()];
        for (int i = 0; i < items.length; i++) items[i] = names.get(all.get(i));
        new AlertDialog.Builder(act)
            .setTitle("Add custom widget")
            .setItems(items, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    bind(all.get(which));
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void bind(AppWidgetProviderInfo info) {
        int id = host.allocateAppWidgetId();
        boolean ok = false;
        try {
            ok = awm.bindAppWidgetIdIfAllowed(id, info.provider);
        } catch (Throwable t) {
            ok = false;
        }
        if (ok) {
            afterBind(id);
            return;
        }
        // permission chaiyo: system le user lai sodhchha
        pendingId = id;
        Intent i = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider);
        try {
            act.startActivityForResult(i, REQ_BIND);
        } catch (Throwable t) {
            pendingId = -1;
            try {
                host.deleteAppWidgetId(id);
            } catch (Throwable e) {
                // ignore
            }
            Toast.makeText(act, "Could not add this widget", Toast.LENGTH_SHORT).show();
        }
    }

    private void afterBind(int id) {
        AppWidgetProviderInfo info = awm.getAppWidgetInfo(id);
        if (info != null && info.configure != null) {
            pendingId = id;
            try {
                host.startAppWidgetConfigureActivityForResult(act, id, 0, REQ_CONFIG, null);
                return;
            } catch (Throwable t) {
                pendingId = -1;
            }
        }
        finish(id);
    }

    private void finish(int id) {
        int old = prefs.getInt("cw_id", -1);
        if (old >= 0 && old != id) {
            if (view != null) root.removeView(view);
            view = null;
            try {
                host.deleteAppWidgetId(old);
            } catch (Throwable t) {
                // already gone
            }
        }
        prefs.edit().putInt("cw_id", id).apply();
        if (!show(id)) Toast.makeText(act, "Could not show this widget", Toast.LENGTH_SHORT).show();
    }

    /** onActivityResult bata call garne. true = yo hamro request thiyo. */
    public boolean handleResult(int req, int res) {
        if (req != REQ_BIND && req != REQ_CONFIG) return false;
        int id = pendingId;
        pendingId = -1;
        if (id < 0) return true;
        if (res == Activity.RESULT_OK) {
            if (req == REQ_BIND) {
                afterBind(id);
            } else {
                finish(id);
            }
        } else {
            try {
                host.deleteAppWidgetId(id);
            } catch (Throwable t) {
                // ignore
            }
        }
        return true;
    }

    // ---------- show ----------
    private boolean show(int id) {
        AppWidgetProviderInfo info = awm.getAppWidgetInfo(id);
        if (info == null) {
            prefs.edit().remove("cw_id").apply();
            try {
                host.deleteAppWidgetId(id);
            } catch (Throwable t) {
                // ignore
            }
            return false;
        }
        if (view != null) root.removeView(view);
        final AppWidgetHostView hv = host.createView(act, id, info);
        view = hv;
        DisplayMetrics dm = act.getResources().getDisplayMetrics();
        float d = dm.density;
        int w = Math.min(Math.max(info.minWidth, (int) (110 * d)), (int) (dm.widthPixels * 0.9f));
        int h = Math.max(info.minHeight, (int) (60 * d));
        try {
            hv.updateAppWidgetSize(null, (int) (w / d), (int) (h / d), (int) (w / d), (int) (h / d));
        } catch (Throwable t) {
            // purano android
        }
        int idx = anchor != null ? root.indexOfChild(anchor) + 1 : root.getChildCount();
        if (idx <= 0) idx = root.getChildCount();
        root.addView(hv, idx, new FrameLayout.LayoutParams(w, h, Gravity.TOP | Gravity.LEFT));
        final int fw = w;
        final int fh = h;
        root.post(new Runnable() {
            @Override
            public void run() {
                float fx = prefs.getFloat("cw_x", 0.93f);
                float fy = prefs.getFloat("cw_y", 0.55f);
                hv.setX(fx * Math.max(0, root.getWidth() - fw));
                hv.setY(fy * Math.max(0, root.getHeight() - fh));
            }
        });
        return true;
    }

    /** Move garepachi (cw_x, cw_y) feri lagaune */
    public void applyPos() {
        final AppWidgetHostView hv = view;
        if (hv == null) return;
        root.post(new Runnable() {
            @Override
            public void run() {
                int vw = hv.getWidth();
                int vh = hv.getHeight();
                if (vw == 0) return;
                hv.setX(prefs.getFloat("cw_x", 0.93f) * Math.max(0, root.getWidth() - vw));
                hv.setY(prefs.getFloat("cw_y", 0.55f) * Math.max(0, root.getHeight() - vh));
            }
        });
    }
}
