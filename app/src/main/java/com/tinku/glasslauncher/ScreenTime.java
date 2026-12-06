package com.tinku.glasslauncher;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Calendar;
import java.util.Map;

/** App ko screen time (aaja ra pichhillo 7 din). "Usage access" permission chahincha. */
final class ScreenTime {
    private ScreenTime() {}

    static boolean hasAccess(Context c) {
        try {
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), c.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) {
            return false;
        }
    }

    private static long usage(UsageStatsManager usm, String pkg, long start, long end) {
        Map<String, UsageStats> m = usm.queryAndAggregateUsageStats(start, end);
        UsageStats u = (m == null) ? null : m.get(pkg);
        return u == null ? 0L : u.getTotalTimeInForeground();
    }

    /** 7 din ko usage (ms): index 0 = 6 din aghi, index 6 = aaja. */
    static long[] week(Context c, String pkg) {
        long[] out = new long[7];
        try {
            UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            for (int k = 0; k <= 6; k++) {
                long start = cal.getTimeInMillis();
                long end = (k == 0) ? now : start + 24L * 3600L * 1000L;
                out[6 - k] = usage(usm, pkg, start, Math.min(end, now));
                cal.add(Calendar.DAY_OF_YEAR, -1);
            }
            return out;
        } catch (Exception e) {
            return out;
        }
    }

    /** Pichhillo 7 din ma har app ko total usage (ms). Access chhaina bhane null. */
    static Map<String, Long> weekTotals(Context c) {
        if (!hasAccess(c)) return null;
        Map<String, Long> out = new java.util.HashMap<String, Long>();
        try {
            UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            Map<String, UsageStats> m = usm.queryAndAggregateUsageStats(now - 7L * 24L * 3600L * 1000L, now);
            if (m != null) {
                for (Map.Entry<String, UsageStats> e : m.entrySet()) {
                    out.put(e.getKey(), e.getValue().getTotalTimeInForeground());
                }
            }
        } catch (Exception e) {
            return null;
        }
        return out;
    }

    /** "Usage access" allow garne sheet. */
    static void accessSheet(final Activity a, Runnable back) {
        LinearLayout b = AppMenu.box(a);
        b.addView(AppMenu.heading(a, "Usage access"));
        TextView msg = AppMenu.text(a,
            "Screen time ra \"Sort by usage\" ko lagi Android ko \"Usage access\" permission chahincha. "
                + "Tinku Glass Launcher lai Allow garnus.", 17, AppMenu.TXT);
        msg.setPadding(0, AppMenu.dp(a, 4), 0, AppMenu.dp(a, 8));
        b.addView(msg);
        final SheetDialog[] dd = new SheetDialog[1];
        b.addView(AppMenu.pillButton(a, "Allow usage access", new Runnable() {
            @Override
            public void run() {
                dd[0].dismiss();
                try {
                    a.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                } catch (Exception e) {
                    // yo phone ma yo page chhaina
                }
            }
        }), AppMenu.pillParams(a));
        dd[0] = new SheetDialog(a, b, 1f, back, false);
        dd[0].open();
    }

    static long today(Context c, String pkg) {
        long[] w = week(c, pkg);
        return w[6];
    }

    static String fmt(long ms) {
        long min = ms / 60000L;
        if (min < 1) return ms > 0 ? "< 1 min" : "0 min";
        long h = min / 60;
        long m = min % 60;
        if (h == 0) return m + " min";
        return h + " h " + m + " min";
    }

    static void show(final Activity a, ResolveInfo info, String name, final Runnable back) {
        final String pkg = info.activityInfo.packageName;
        LinearLayout b = AppMenu.box(a);
        b.addView(AppMenu.heading(a, "Screen Time"));
        b.addView(AppMenu.text(a, name, 18, AppMenu.SUB));

        if (!hasAccess(a)) {
            TextView msg = AppMenu.text(a,
                "Screen time dekhauna Android ko \"Usage access\" permission chahincha. "
                    + "Tinku Glass Launcher lai Allow garnus.", 17, AppMenu.TXT);
            msg.setPadding(0, AppMenu.dp(a, 16), 0, AppMenu.dp(a, 8));
            b.addView(msg);
            final SheetDialog[] dd = new SheetDialog[1];
            TextView btn = AppMenu.pillButton(a, "Allow usage access", new Runnable() {
                @Override
                public void run() {
                    dd[0].dismiss();
                    try {
                        a.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                    } catch (Exception e) {
                        // yo phone ma yo page chhaina
                    }
                }
            });
            b.addView(btn, AppMenu.pillParams(a));
            dd[0] = new SheetDialog(a, b, 1f, back, false);
            dd[0].open();
            return;
        }

        long[] w = week(a, pkg);
        long total = 0;
        long max = 0;
        for (long v : w) {
            total += v;
            if (v > max) max = v;
        }
        TextView big = AppMenu.text(a, fmt(w[6]), 40, AppMenu.TXT);
        big.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        big.setPadding(0, AppMenu.dp(a, 14), 0, 0);
        b.addView(big);
        b.addView(AppMenu.text(a, "aaja", 16, AppMenu.SUB));

        TextView wk = AppMenu.text(a, "Pichhillo 7 din: " + fmt(total) + "  \u00B7  din ko aausat " + fmt(total / 7),
            16, AppMenu.SUB);
        wk.setPadding(0, AppMenu.dp(a, 14), 0, AppMenu.dp(a, 12));
        b.addView(wk);

        LinearLayout chart = new LinearLayout(a);
        chart.setOrientation(LinearLayout.HORIZONTAL);
        chart.setGravity(Gravity.BOTTOM);
        String[] letters = { "S", "M", "T", "W", "T", "F", "S" };
        Calendar cal = Calendar.getInstance();
        int todayIdx = cal.get(Calendar.DAY_OF_WEEK) - 1;
        int maxBar = AppMenu.dp(a, 110);
        for (int i = 0; i < 7; i++) {
            LinearLayout col = new LinearLayout(a);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            int h = max > 0 ? (int) (maxBar * (w[i] / (double) max)) : 0;
            if (w[i] > 0 && h < AppMenu.dp(a, 4)) h = AppMenu.dp(a, 4);
            View bar = new View(a);
            GradientDrawable g = new GradientDrawable();
            g.setColor(i == 6 ? 0xFF4FC3F7 : 0xFF6E6E6E);
            g.setCornerRadius(AppMenu.dp(a, 5));
            bar.setBackground(g);
            col.addView(bar, new LinearLayout.LayoutParams(AppMenu.dp(a, 20), Math.max(h, 1)));
            int dayIdx = ((todayIdx - (6 - i)) % 7 + 7) % 7;
            TextView lt = AppMenu.text(a, letters[dayIdx], 14, i == 6 ? AppMenu.TXT : AppMenu.SUB);
            lt.setGravity(Gravity.CENTER);
            lt.setPadding(0, AppMenu.dp(a, 6), 0, 0);
            col.addView(lt);
            chart.addView(col, new LinearLayout.LayoutParams(0,
                maxBar + AppMenu.dp(a, 30), 1f));
        }
        b.addView(chart, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        SheetDialog d = new SheetDialog(a, b, 1f, back, false);
        d.open();
    }
}
