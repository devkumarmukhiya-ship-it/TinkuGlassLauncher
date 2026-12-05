package com.tinku.glasslauncher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.LauncherApps;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * App ma right swipe garda aaune pop-up: app shortcuts, aajako screen time, app info.
 * "Edit Pop-Up" bata kun kun dekhaune bhanera chhannus.
 */
final class AppPopup {
    private AppPopup() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("tinku", Context.MODE_PRIVATE);
    }

    private static boolean on(Context c, String pkg, String item) {
        return sp(c).getBoolean("pop:" + pkg + ":" + item, true);
    }

    private static void set(Context c, String pkg, String item, boolean v) {
        sp(c).edit().putBoolean("pop:" + pkg + ":" + item, v).apply();
    }

    /** App ka shortcut haru (Android 7.1+, ra launcher default home bhaye matra). */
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
                    if (out.size() >= 5) break;
                }
            }
        } catch (Exception e) {
            // default launcher haina: shortcut dekhaudaina
        }
        return out;
    }

    @android.annotation.TargetApi(25)
    private static void addShortcuts(final Activity a, LinearLayout b, String pkg, final SheetDialog[] dd) {
        for (final ShortcutInfo s : shortcuts(a, pkg)) {
            b.addView(AppMenu.card(a, AppMenu.circleIcon(a, android.R.drawable.ic_menu_directions),
                s.getShortLabel(), null, null, new Runnable() {
                    @Override
                    public void run() {
                        dd[0].dismiss();
                        try {
                            LauncherApps la = (LauncherApps) a.getSystemService(Context.LAUNCHER_APPS_SERVICE);
                            la.startShortcut(s, null, null);
                        } catch (Exception e) {
                            // shortcut khulna sakena
                        }
                    }
                }));
        }
    }

    static void show(final Activity a, final ResolveInfo info, String name) {
        final String pkg = info.activityInfo.packageName;
        LinearLayout b = AppMenu.box(a);

        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView ic = new ImageView(a);
        ic.setImageDrawable(info.loadIcon(a.getPackageManager()));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(AppMenu.dp(a, 44), AppMenu.dp(a, 44));
        ilp.rightMargin = AppMenu.dp(a, 14);
        head.addView(ic, ilp);
        head.addView(AppMenu.text(a, name, 26, AppMenu.TXT));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hp.bottomMargin = AppMenu.dp(a, 16);
        b.addView(head, hp);

        final SheetDialog[] dd = new SheetDialog[1];

        b.addView(AppMenu.card(a, AppMenu.circleIcon(a, android.R.drawable.ic_media_play), "Open " + name,
            null, null, new Runnable() {
                @Override
                public void run() {
                    dd[0].dismiss();
                    Intent i = new Intent(Intent.ACTION_MAIN);
                    i.addCategory(Intent.CATEGORY_LAUNCHER);
                    i.setClassName(pkg, info.activityInfo.name);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    a.startActivity(i);
                }
            }));

        if (on(a, pkg, "time") && ScreenTime.hasAccess(a)) {
            b.addView(AppMenu.card(a, AppMenu.circleGlyph(a, Glyphs.HOURGLASS), "Today",
                ScreenTime.fmt(ScreenTime.today(a, pkg)), null, null));
        }

        if (on(a, pkg, "short") && Build.VERSION.SDK_INT >= 25) {
            addShortcuts(a, b, pkg, dd);
        }

        if (on(a, pkg, "info")) {
            b.addView(AppMenu.card(a, AppMenu.circleIcon(a, android.R.drawable.ic_menu_info_details),
                "App info", null, null, new Runnable() {
                    @Override
                    public void run() {
                        dd[0].dismiss();
                        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                        i.setData(Uri.parse("package:" + pkg));
                        a.startActivity(i);
                    }
                }));
        }

        dd[0] = new SheetDialog(a, b, 1f, null, false);
        dd[0].open();
    }

    /** "Edit <app> Pop-Up": pop-up ma kun kun kura dekhaune. */
    static void edit(final Activity a, ResolveInfo info, String name, Runnable back) {
        final String pkg = info.activityInfo.packageName;
        LinearLayout b = AppMenu.box(a);
        b.addView(AppMenu.heading(a, "Edit " + name + " Pop-Up"));
        TextView note = AppMenu.text(a, "Drawer ma " + name + " ma right tira swipe garda yo pop-up aauchha.",
            16, AppMenu.SUB);
        note.setPadding(AppMenu.dp(a, 2), 0, 0, AppMenu.dp(a, 14));
        b.addView(note);
        addToggle(a, b, pkg, "short", "App shortcuts",
            "App ka shortcut haru (default launcher bhaye matra)", Glyphs.POPUP);
        addToggle(a, b, pkg, "time", "Screen time", "Aajako screen time (Usage access chahincha)", Glyphs.HOURGLASS);
        addToggle(a, b, pkg, "info", "App info", null, -1);
        new SheetDialog(a, b, 1f, back, false).open();
    }

    private static void addToggle(final Activity a, LinearLayout b, final String pkg, final String item,
                                  String title, String sub, int glyph) {
        final AppMenu.ToggleView tg = new AppMenu.ToggleView(a, on(a, pkg, item));
        View lead = glyph >= 0 ? AppMenu.circleGlyph(a, glyph)
            : AppMenu.circleIcon(a, android.R.drawable.ic_menu_info_details);
        b.addView(AppMenu.card(a, lead, title, sub, tg, new Runnable() {
            @Override
            public void run() {
                boolean now = !on(a, pkg, item);
                set(a, pkg, item, now);
                tg.set(now);
            }
        }));
    }
}
