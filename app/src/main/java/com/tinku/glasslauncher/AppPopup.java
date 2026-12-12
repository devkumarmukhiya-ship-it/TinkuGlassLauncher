package com.tinku.glasslauncher;

import android.app.Activity;
import android.app.Dialog;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.service.notification.StatusBarNotification;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * App ma left -> right swipe garda aaune pop-up card (Niagara jastai):
 *   mathi: [open icon] App ko naam (thichda app khulchha)
 *   bhitra: app ko notification, tapai le thapeko app haru, app ka shortcut haru
 *   kehi chhaina bhane: "Notifications appear here..." (card ma long-press -> Edit Pop-Up)
 */
final class AppPopup {
    private static final int CARD_BG = 0xFFEBEBEB;
    private static final int TXT = 0xFF3A3A3A;
    private static final int SUB = 0xFF6B6B6B;

    private AppPopup() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("tinku", Context.MODE_PRIVATE);
    }

    private static boolean on(Context c, String pkg, String item, boolean def) {
        return sp(c).getBoolean("pop:" + pkg + ":" + item, def);
    }

    private static void set(Context c, String pkg, String item, boolean v) {
        sp(c).edit().putBoolean("pop:" + pkg + ":" + item, v).apply();
    }

    // ----- pop-up ma thapeka app haru -----
    private static List<String> addedApps(Context c, String pkg) {
        List<String> out = new ArrayList<String>();
        String raw = sp(c).getString("popapps:" + pkg, "");
        if (raw.length() > 0) {
            for (String p : raw.split(",")) {
                if (p.length() > 0 && !out.contains(p)) out.add(p);
            }
        }
        return out;
    }

    private static void saveAdded(Context c, String pkg, List<String> l) {
        sp(c).edit().putString("popapps:" + pkg, TextUtils.join(",", l)).apply();
    }

    private static int dp(Context c, int v) {
        return AppMenu.dp(c, v);
    }

    private static void launch(Activity a, ResolveInfo info) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setClassName(info.activityInfo.packageName, info.activityInfo.name);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
        } catch (Exception e) {
            // app khulna sakena
        }
    }

    private static void launchPkg(Activity a, String pkg) {
        Intent i = a.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i != null) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
        }
    }

    /** App ka shortcut haru (Android 7.1+, ra Tinku default home bhaye matra). */
    @android.annotation.TargetApi(25)
    private static List<ShortcutInfo> shortcuts(Activity a, String pkg) {
        List<ShortcutInfo> out = new ArrayList<ShortcutInfo>();
        try {
            LauncherApps la = (LauncherApps) a.getSystemService(Context.LAUNCHER_APPS_SERVICE);
            if (la == null) return out;
            LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
            q.setPackage(pkg);
            q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
            List<ShortcutInfo> l = la.getShortcuts(q, android.os.Process.myUserHandle());
            if (l != null) {
                for (ShortcutInfo s : l) {
                    if (s.isEnabled() && s.getShortLabel() != null) out.add(s);
                    if (out.size() >= 6) break;
                }
            }
        } catch (Exception e) {
            // default launcher haina: shortcut dekhaudaina
        }
        return out;
    }

    // ===================== pop-up card =====================

    private static LinearLayout row(Activity a, View lead, CharSequence title, CharSequence sub,
                                    final Runnable click) {
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(a, 12), dp(a, 7), dp(a, 8), dp(a, 7));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(a, 50), dp(a, 50));
        llp.rightMargin = dp(a, 28);
        r.addView(lead, llp);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = AppMenu.text(a, title, sub == null ? 21 : 18, TXT);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(t);
        if (sub != null) {
            TextView s = AppMenu.text(a, sub, 15, SUB);
            s.setMaxLines(2);
            s.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(s);
        }
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (click != null) {
            r.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    click.run();
                }
            });
        }
        return r;
    }

    /** Shortcut icon: chhoto icon, seto chaukor ma. */
    private static View tile(Activity a, Drawable d) {
        FrameLayout f = new FrameLayout(a);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFFAFAFA);
        g.setCornerRadius(dp(a, 15));
        g.setStroke(1, 0x14000000);
        f.setBackground(g);
        ImageView iv = new ImageView(a);
        iv.setImageDrawable(d);
        f.addView(iv, new FrameLayout.LayoutParams(dp(a, 28), dp(a, 28), Gravity.CENTER));
        return f;
    }

    private static ImageView appIcon(Activity a, Drawable d) {
        ImageView iv = new ImageView(a);
        iv.setImageDrawable(d);
        return iv;
    }

    /**
     * @param anchorY swipe gareko app ko row ko tichhe (screen y). Card tyahi nira khulchha.
     */
    static void show(final Activity a, final ResolveInfo info, final String name, final float anchorY) {
        final String pkg = info.activityInfo.packageName;
        final PackageManager pm = a.getPackageManager();
        final Dialog d = new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final FrameLayout root = new FrameLayout(a);
        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });

        final float[] last = new float[2];
        final LinearLayout card = new LinearLayout(a) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent e) {
                last[0] = e.getRawX();
                last[1] = e.getRawY();
                return super.dispatchTouchEvent(e);
            }
        };
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(AppMenu.round(CARD_BG, dp(a, 36)));
        card.setPadding(dp(a, 14), dp(a, 8), dp(a, 14), dp(a, 14));
        card.setClickable(true);

        // ---- header: [open icon] naam  (thichda app khulchha)
        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(a, 12), dp(a, 14), dp(a, 12), dp(a, 12));
        ImageView open = new ImageView(a);
        open.setImageDrawable(new Glyphs(Glyphs.POPUP, 0xFF5A5A5A));
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(dp(a, 24), dp(a, 24));
        olp.rightMargin = dp(a, 14);
        head.addView(open, olp);
        TextView nm = AppMenu.text(a, name, 19, 0xFF555555);
        nm.setTypeface(Typeface.DEFAULT_BOLD);
        nm.setSingleLine(true);
        nm.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(nm);
        head.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                launch(a, info);
            }
        });
        card.addView(head);

        int rows = 0;

        // ---- 1) app ko notification (Notification access chahincha)
        if (on(a, pkg, "notif", true)) {
            List<StatusBarNotification> ns = MediaNotifService.activeFor(pkg);
            if (ns != null) {
                int n = 0;
                for (final StatusBarNotification sbn : ns) {
                    if (n >= 3) break;
                    Notification nt = sbn.getNotification();
                    if (nt == null || nt.extras == null) continue;
                    CharSequence title = nt.extras.getCharSequence(Notification.EXTRA_TITLE);
                    CharSequence text = nt.extras.getCharSequence(Notification.EXTRA_TEXT);
                    if (title == null && text == null) continue;
                    final PendingIntent pi = nt.contentIntent;
                    card.addView(row(a, appIcon(a, info.loadIcon(pm)),
                        title == null ? name : title, text == null ? "" : text, new Runnable() {
                            @Override
                            public void run() {
                                d.dismiss();
                                try {
                                    if (pi != null) pi.send();
                                    else launch(a, info);
                                } catch (Exception e) {
                                    launch(a, info);
                                }
                            }
                        }));
                    n++;
                    rows++;
                }
            }
        }

        // ---- 2) tapai le thapeka app haru
        for (final String p : addedApps(a, pkg)) {
            Intent li = pm.getLaunchIntentForPackage(p);
            if (li == null) continue;
            ResolveInfo ri = pm.resolveActivity(li, 0);
            if (ri == null) continue;
            card.addView(row(a, appIcon(a, AppAdapter.iconOf(a, ri, 0xFF444444)),
                AppAdapter.labelOf(a, ri), null, new Runnable() {
                    @Override
                    public void run() {
                        d.dismiss();
                        launchPkg(a, p);
                    }
                }));
            rows++;
        }

        // ---- 3) app ka shortcut haru
        if (on(a, pkg, "short", true) && Build.VERSION.SDK_INT >= 25) {
            rows += addShortcuts(a, card, pkg, d);
        }

        // ---- permission chhaina bhane sidhai on garne row
        LauncherApps host = (LauncherApps) a.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        if (Build.VERSION.SDK_INT >= 25 && on(a, pkg, "short", true)
                && (host == null || !host.hasShortcutHostPermission())) {
            card.addView(row(a, tile(a, new Glyphs(Glyphs.POPUP, 0xFF555555)),
                "Set Tinku as default home", "Shortcut dekhauna", () -> {
                    d.dismiss();
                    a.startActivity(new android.content.Intent("android.settings.HOME_SETTINGS"));
                }));
            rows++;
        }
        if (on(a, pkg, "notif", true) && MediaNotifService.activeFor(pkg) == null) {
            card.addView(row(a, tile(a, new Glyphs(Glyphs.MUSIC, 0xFF555555)),
                "Turn on notification access", "Notification dekhauna", () -> {
                    d.dismiss();
                    a.startActivity(new android.content.Intent(
                        "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
                }));
            rows++;
        }

        // ---- 4) aajako screen time (optional)
        if (on(a, pkg, "time", false) && ScreenTime.hasAccess(a)) {
            card.addView(row(a, tile(a, new Glyphs(Glyphs.HOURGLASS, 0xFF555555)), "Today: "
                + ScreenTime.fmt(ScreenTime.today(a, pkg)), null, null));
            rows++;
        }

        // ---- kehi chhaina bhane sahayog ko text
        if (rows == 0) {
            String edit = "Edit " + name + " Pop-Up";
            String full = "Notifications appear here.\nLong-press this pop-up and tap on " + edit
                + " to add apps.";
            SpannableStringBuilder sb = new SpannableStringBuilder(full);
            int at = full.indexOf(edit);
            sb.setSpan(new StyleSpan(Typeface.ITALIC), at, at + edit.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            TextView empty = AppMenu.text(a, sb, 17, SUB);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(a, 14), dp(a, 22), dp(a, 14), dp(a, 18));
            card.addView(empty);
        }

        // ---- card ma (ra tyo ko har row ma) long-press: "Edit <App> Pop-Up"
        View.OnLongClickListener editLong = new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showEditChip(a, d, root, info, name, last[0], last[1]);
                return true;
            }
        };
        card.setOnLongClickListener(editLong);
        for (int i = 0; i < card.getChildCount(); i++) {
            card.getChildAt(i).setOnLongClickListener(editLong);
        }

        DisplayMetricsHolder dm = new DisplayMetricsHolder(a);
        int cardW = dm.w - dp(a, 88);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(cardW,
            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT);
        clp.leftMargin = dp(a, 44);
        card.setVisibility(View.INVISIBLE);
        root.addView(card, clp);

        d.setContentView(root);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        d.show();

        root.post(new Runnable() {
            @Override
            public void run() {
                int[] loc = new int[2];
                root.getLocationOnScreen(loc);
                int ch = card.getHeight();
                float top = anchorY - loc[1] - ch / 2f;
                float max = root.getHeight() - ch - dp(a, 12);
                top = Math.max(dp(a, 12), Math.min(max < dp(a, 12) ? dp(a, 12) : max, top));
                card.setTranslationY(top);
                card.setPivotX(0f);
                card.setPivotY(ch / 2f);
                card.setScaleX(0.9f);
                card.setScaleY(0.9f);
                card.setAlpha(0f);
                card.setVisibility(View.VISIBLE);
                card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(150).start();
            }
        });
    }

    private static final class DisplayMetricsHolder {
        final int w;

        DisplayMetricsHolder(Activity a) {
            w = a.getResources().getDisplayMetrics().widthPixels;
        }
    }

    @android.annotation.TargetApi(25)
    private static int addShortcuts(final Activity a, LinearLayout card, String pkg, final Dialog d) {
        int n = 0;
        final LauncherApps la = (LauncherApps) a.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        if (la == null) return 0;
        int dpi = a.getResources().getDisplayMetrics().densityDpi;
        for (final ShortcutInfo s : shortcuts(a, pkg)) {
            Drawable ic = null;
            try {
                ic = la.getShortcutIconDrawable(s, dpi);
            } catch (Exception e) {
                // icon paina sakiyena
            }
            if (ic == null) ic = new Glyphs(Glyphs.POPUP, 0xFF555555);
            card.addView(row(a, tile(a, ic), s.getShortLabel(), null, new Runnable() {
                @Override
                public void run() {
                    d.dismiss();
                    try {
                        la.startShortcut(s, null, null);
                    } catch (Exception e) {
                        // shortcut khulna sakena
                    }
                }
            }));
            n++;
        }
        return n;
    }

    /** Long-press gareko thau ma "Edit <App> Pop-Up" ko chhoto button. */
    private static void showEditChip(final Activity a, final Dialog d, FrameLayout root,
                                     final ResolveInfo info, final String name, float rawX, float rawY) {
        final TextView chip = AppMenu.text(a, "Edit " + name + " Pop-Up", 18, 0xFFF2F2F2);
        chip.setBackground(AppMenu.round(0xFF2A2A2A, dp(a, 22)));
        chip.setPadding(dp(a, 22), dp(a, 14), dp(a, 22), dp(a, 14));
        chip.setSingleLine(true);
        chip.setEllipsize(TextUtils.TruncateAt.END);
        chip.setMaxWidth(a.getResources().getDisplayMetrics().widthPixels - dp(a, 60));
        int[] loc = new int[2];
        root.getLocationOnScreen(loc);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP | Gravity.LEFT);
        lp.leftMargin = dp(a, 30);
        lp.topMargin = (int) Math.max(dp(a, 20), rawY - loc[1] - dp(a, 70));
        chip.setElevation(dp(a, 8));
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                edit(a, info, name, null);
            }
        });
        root.addView(chip, lp);
    }

    // ===================== Edit Pop-Up =====================

    /** "Edit <app> Pop-Up": kun kun dekhaune, ra aru app thapne. */
    static void edit(final Activity a, final ResolveInfo info, final String name, final Runnable back) {
        final String pkg = info.activityInfo.packageName;
        LinearLayout b = AppMenu.box(a);
        b.addView(AppMenu.heading(a, "Edit " + name + " Pop-Up"));
        TextView note = AppMenu.text(a, "Drawer ya home ma " + name + " ma left bata right tira swipe garda yo pop-up aauchha.",
            16, AppMenu.SUB);
        note.setPadding(AppMenu.dp(a, 2), 0, 0, AppMenu.dp(a, 14));
        b.addView(note);

        addToggle(a, b, pkg, "short", true, "App shortcuts",
            "App ka shortcut haru (Tinku default home bhaye matra)", Glyphs.POPUP);
        addToggle(a, b, pkg, "notif", true, "Notifications",
            "App ko notification (Notification access chahincha)", Glyphs.MUSIC);
        addToggle(a, b, pkg, "time", false, "Screen time",
            "Aajako screen time (Usage access chahincha)", Glyphs.HOURGLASS);

        b.addView(AppMenu.label(a, "Apps in this pop-up"));
        final SheetDialog[] dd = new SheetDialog[1];
        for (final String p : addedApps(a, pkg)) {
            Intent li = a.getPackageManager().getLaunchIntentForPackage(p);
            if (li == null) continue;
            ResolveInfo ri = a.getPackageManager().resolveActivity(li, 0);
            if (ri == null) continue;
            b.addView(AppMenu.card(a, AppMenu.preview(a, ri.loadIcon(a.getPackageManager()), 44),
                AppAdapter.labelOf(a, ri), null, AppMenu.text(a, "\u2715", 22, AppMenu.SUB),
                new Runnable() {
                    @Override
                    public void run() {
                        List<String> l = addedApps(a, pkg);
                        l.remove(p);
                        saveAdded(a, pkg, l);
                        dd[0].dismiss();
                        edit(a, info, name, back);
                    }
                }));
        }
        b.addView(AppMenu.card(a, AppMenu.circleIcon(a, android.R.drawable.ic_menu_add), "Add apps", null, null,
            new Runnable() {
                @Override
                public void run() {
                    dd[0].dismiss();
                    pickApps(a, info, name, back);
                }
            }));

        dd[0] = new SheetDialog(a, b, 1f, back, false);
        dd[0].open();
    }

    private static void addToggle(final Activity a, LinearLayout b, final String pkg, final String item,
                                  final boolean def, String title, String sub, int glyph) {
        final AppMenu.ToggleView tg = new AppMenu.ToggleView(a, on(a, pkg, item, def));
        b.addView(AppMenu.card(a, AppMenu.circleGlyph(a, glyph), title, sub, tg, new Runnable() {
            @Override
            public void run() {
                boolean now = !on(a, pkg, item, def);
                set(a, pkg, item, now);
                tg.set(now);
            }
        }));
    }

    /** Pop-up ma thapne app haru chhannus (tick = thapieko). */
    private static void pickApps(final Activity a, final ResolveInfo info, final String name, final Runnable back) {
        final String pkg = info.activityInfo.packageName;
        final PackageManager pm = a.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(main, 0);
        final Context ctx = a;
        Collections.sort(apps, new Comparator<ResolveInfo>() {
            @Override
            public int compare(ResolveInfo x, ResolveInfo y) {
                return AppAdapter.labelOf(ctx, x).compareToIgnoreCase(AppAdapter.labelOf(ctx, y));
            }
        });

        LinearLayout b = AppMenu.box(a);
        final SheetDialog[] dd = new SheetDialog[1];
        TextView h = AppMenu.heading(a, "Add apps to " + name + " Pop-Up");
        h.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dd[0].back();
            }
        });
        b.addView(h);
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        for (final ResolveInfo ri : apps) {
            final String p = ri.activityInfo.packageName;
            if (p.equals(pkg) || !seen.add(p)) continue;
            final FavEditor.CheckBoxView cb = new FavEditor.CheckBoxView(a, addedApps(a, pkg).contains(p));
            final LinearLayout holder = new LinearLayout(a);
            holder.addView(cb, new LinearLayout.LayoutParams(AppMenu.dp(a, 28), AppMenu.dp(a, 28)));
            b.addView(AppMenu.card(a, AppMenu.preview(a, ri.loadIcon(pm), 44), AppAdapter.labelOf(a, ri), null,
                holder, new Runnable() {
                    @Override
                    public void run() {
                        List<String> l = addedApps(a, pkg);
                        boolean nowOn = !l.contains(p);
                        if (nowOn) l.add(p); else l.remove(p);
                        saveAdded(a, pkg, l);
                        cb.set(nowOn);
                    }
                }));
        }
        dd[0] = new SheetDialog(a, b, 0.7f, new Runnable() {
            @Override
            public void run() {
                edit(a, info, name, back);
            }
        }, false);
        dd[0].open();
    }
}
