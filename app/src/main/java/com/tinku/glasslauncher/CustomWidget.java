package com.tinku.glasslauncher;

import android.app.Activity;
import android.app.Dialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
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
    private int dpi(float v) {
        return (int) (v * act.getResources().getDisplayMetrics().density);
    }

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
        final java.util.Map<AppWidgetProviderInfo, String> apps =
            new java.util.HashMap<AppWidgetProviderInfo, String>();
        final java.util.Map<AppWidgetProviderInfo, String> labels =
            new java.util.HashMap<AppWidgetProviderInfo, String>();
        float dens = act.getResources().getDisplayMetrics().density;
        for (AppWidgetProviderInfo i : all) {
            String app = i.provider.getPackageName();
            try {
                app = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(app, 0)));
            } catch (Throwable t) {
                // package ko naam nai
            }
            String lbl;
            try {
                lbl = i.loadLabel(pm);
            } catch (Throwable t) {
                lbl = i.provider.getShortClassName();
            }
            // ek-nai naam ka widget chinna: size pani dekhaune
            lbl = lbl + "  \u00b7  " + (int) (i.minWidth / dens) + " \u00d7 " + (int) (i.minHeight / dens) + " dp";
            apps.put(i, app);
            labels.put(i, lbl);
        }
        Collections.sort(all, new Comparator<AppWidgetProviderInfo>() {
            @Override
            public int compare(AppWidgetProviderInfo a, AppWidgetProviderInfo b) {
                int c = apps.get(a).compareToIgnoreCase(apps.get(b));
                return c != 0 ? c : labels.get(a).compareToIgnoreCase(labels.get(b));
            }
        });

        final Dialog d = new Dialog(act);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dpi(20), dpi(20), dpi(20), dpi(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFF1F1F1);
        bg.setCornerRadius(dpi(24));
        box.setBackground(bg);

        TextView title = new TextView(act);
        title.setText("Add custom widget");
        title.setTextSize(22);
        title.setTextColor(0xFF111111);
        title.setPadding(dpi(4), 0, 0, dpi(10));
        box.addView(title);

        ScrollView sv = new ScrollView(act);
        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        for (final AppWidgetProviderInfo info : all) {
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dpi(6), dpi(12), dpi(6), dpi(12));
            TextView a = new TextView(act);
            a.setText(apps.get(info));
            a.setTextSize(17);
            a.setTextColor(0xFF111111);
            row.addView(a);
            TextView l = new TextView(act);
            l.setText(labels.get(info));
            l.setTextSize(13);
            l.setTextColor(0xFF555555);
            row.addView(l);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    d.dismiss();
                    bind(info);
                }
            });
            list.addView(row);
            View div = new View(act);
            div.setBackgroundColor(0x1F000000);
            list.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        }
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView cancel = new TextView(act);
        cancel.setText("Cancel");
        cancel.setTextSize(16);
        cancel.setTextColor(0xFF00695C);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, dpi(12), 0, dpi(6));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        box.addView(cancel);

        d.setContentView(box);
        d.show();
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            DisplayMetrics dm = act.getResources().getDisplayMetrics();
            w.setLayout((int) (dm.widthPixels * 0.92f), (int) (dm.heightPixels * 0.82f));
        }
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
