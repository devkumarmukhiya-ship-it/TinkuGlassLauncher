package com.tinku.glasslauncher;

import android.app.Activity;
import android.app.Dialog;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * "Your Favourites" page: Selected (4-dot handle le tal/mathi sarne), Sort Apps by Usage,
 * Suggestions (tick garera favourite thapne), Done.
 */
final class FavEditor {
    interface Host {
        List<ResolveInfo> allApps();

        /** Ahilako favourites (order sanga, package naam). */
        List<String> currentOrder();

        /** Naya order save garne ra home refresh garne. */
        void save(List<String> order);
    }

    private static final int ROW_DP = 80;
    private static final int TXT = 0xFFF2F2F2;
    private static final int SUB = 0xFFB5B5B5;

    private final Activity a;
    private final Host host;
    private final List<ResolveInfo> all;
    private final List<String> sel;
    private Map<String, Long> usage;
    private Dialog d;
    private ScrollView sv;
    private LinearLayout selBox;
    private LinearLayout sugBox;

    // drag state
    private int dragIdx = -1;
    private float dragStartRaw;

    private FavEditor(Activity a, Host host) {
        this.a = a;
        this.host = host;
        this.all = host.allApps();
        this.sel = new ArrayList<String>(host.currentOrder());
        this.usage = ScreenTime.weekTotals(a);
    }

    static void show(Activity a, Host host) {
        new FavEditor(a, host).open();
    }

    private int dp(int v) {
        return AppMenu.dp(a, v);
    }

    private ResolveInfo app(String pkg) {
        for (ResolveInfo r : all) {
            if (r.activityInfo.packageName.equals(pkg)) return r;
        }
        return null;
    }

    private long use(String pkg) {
        if (usage == null) return 0L;
        Long v = usage.get(pkg);
        return v == null ? 0L : v;
    }

    // ===================== page =====================

    private void open() {
        d = new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        FrameLayout root = new FrameLayout(a);
        root.setBackgroundColor(0xEE0A0A0A);

        sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout page = new LinearLayout(a);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(26), dp(78), dp(26), dp(150));

        TextView title = AppMenu.text(a, "Your Favourites", 44, 0xFFFFFFFF);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setPadding(0, 0, 0, dp(22));
        page.addView(title);

        page.addView(infoCard(Glyphs.STAR, "Favourites appear on your home screen for quick access"));
        page.addView(infoCard(Glyphs.CHECKCIRCLE, "Most people choose their 4 to 8 most-used apps"));

        page.addView(sectionLabel("Selected"));
        selBox = new LinearLayout(a);
        selBox.setOrientation(LinearLayout.VERTICAL);
        page.addView(selBox);

        LinearLayout sort = squareRow(Glyphs.SORT, "Sort Apps by Usage", new Runnable() {
            @Override
            public void run() {
                sortByUsage();
            }
        });
        LinearLayout.LayoutParams slp = (LinearLayout.LayoutParams) sort.getLayoutParams();
        slp.topMargin = dp(6);
        page.addView(sort);

        page.addView(sectionLabel("Suggestions"));
        sugBox = new LinearLayout(a);
        sugBox.setOrientation(LinearLayout.VERTICAL);
        page.addView(sugBox);

        sv.addView(page);
        root.addView(sv, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Done (floating)
        LinearLayout done = new LinearLayout(a);
        done.setOrientation(LinearLayout.HORIZONTAL);
        done.setGravity(Gravity.CENTER);
        done.setPadding(dp(30), dp(18), dp(36), dp(18));
        done.setBackground(AppMenu.round(0xFFB9B9B9, dp(30)));
        ImageView tick = new ImageView(a);
        tick.setImageDrawable(new Glyphs(Glyphs.CHECKCIRCLE, 0xFFFFFFFF));
        done.addView(tick, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView dt = AppMenu.text(a, "Done", 22, 0xFFFFFFFF);
        dt.setPadding(dp(14), 0, 0, 0);
        done.addView(dt);
        done.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.RIGHT);
        dlp.rightMargin = dp(26);
        dlp.bottomMargin = dp(52);
        root.addView(done, dlp);

        d.setContentView(root);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        // Done thichda ya Back garda: save huncha
        d.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface dialog) {
                host.save(new ArrayList<String>(sel));
            }
        });

        rebuild();
        d.show();
        FontKit.apply(a, d.getWindow().getDecorView(), FontKit.ALL);
    }

    private TextView sectionLabel(String s) {
        TextView t = AppMenu.text(a, s, 22, TXT);
        t.setPadding(dp(4), dp(26), 0, dp(10));
        return t;
    }

    private View squareIcon(int glyph) {
        FrameLayout f = new FrameLayout(a);
        f.setBackground(AppMenu.round(0xFFD3D3D3, dp(16)));
        ImageView iv = new ImageView(a);
        iv.setImageDrawable(new Glyphs(glyph, 0xFF2A2A2A));
        f.addView(iv, new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER));
        return f;
    }

    private LinearLayout infoCard(int glyph, String text) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        c.setBackground(AppMenu.round(0x1AFFFFFF, dp(20)));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(52), dp(52));
        ilp.rightMargin = dp(20);
        c.addView(squareIcon(glyph), ilp);
        TextView t = AppMenu.text(a, text, 20, TXT);
        c.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        c.setLayoutParams(lp);
        return c;
    }

    private LinearLayout squareRow(int glyph, String text, final Runnable click) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(8), dp(10), dp(8), dp(10));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(52), dp(52));
        ilp.rightMargin = dp(20);
        c.addView(squareIcon(glyph), ilp);
        c.addView(AppMenu.text(a, text, 21, TXT));
        c.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                click.run();
            }
        });
        c.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }

    // ===================== lists =====================

    private void rebuild() {
        selBox.removeAllViews();
        for (int i = 0; i < sel.size(); i++) {
            ResolveInfo r = app(sel.get(i));
            if (r == null) continue;
            selBox.addView(appRow(r, true, i), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ROW_DP)));
        }
        sugBox.removeAllViews();
        List<ResolveInfo> sug = new ArrayList<ResolveInfo>();
        Set<String> seen = new HashSet<String>(sel);
        for (ResolveInfo r : all) {
            String p = r.activityInfo.packageName;
            if (seen.add(p)) sug.add(r);
        }
        if (usage != null) {
            Collections.sort(sug, new Comparator<ResolveInfo>() {
                @Override
                public int compare(ResolveInfo x, ResolveInfo y) {
                    return Long.compare(use(y.activityInfo.packageName), use(x.activityInfo.packageName));
                }
            });
        }
        int n = 0;
        for (ResolveInfo r : sug) {
            if (n++ >= 60) break;
            sugBox.addView(appRow(r, false, -1), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ROW_DP)));
        }
    }

    private View appRow(final ResolveInfo r, final boolean selected, final int index) {
        final String pkg = r.activityInfo.packageName;
        final LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), 0, 0, 0);

        CheckBoxView cb = new CheckBoxView(a, selected);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(28), dp(28));
        clp.rightMargin = dp(22);
        row.addView(cb, clp);

        ImageView ic = new ImageView(a);
        ic.setImageDrawable(AppAdapter.iconOf(a, r, 0xFFFFFFFF));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(52), dp(52));
        ilp.rightMargin = dp(18);
        row.addView(ic, ilp);

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView nm = AppMenu.text(a, AppAdapter.labelOf(a, r), 20, TXT);
        nm.setSingleLine(true);
        nm.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(nm);
        if (selected && usage != null && use(pkg) < 5L * 60L * 1000L) {
            col.addView(AppMenu.text(a, "Rarely used", 15, SUB));
        }
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        View.OnClickListener toggle = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selected) sel.remove(pkg); else if (!sel.contains(pkg)) sel.add(pkg);
                rebuild();
            }
        };
        cb.setOnClickListener(toggle);
        if (!selected) row.setOnClickListener(toggle);

        if (selected) {
            DotsHandle h = new DotsHandle(a);
            row.addView(h, new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.MATCH_PARENT));
            attachDrag(h, row, index);
        }
        return row;
    }

    // ===================== drag to reorder =====================

    private void attachDrag(final View handle, final View row, final int index) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int n = selBox.getChildCount();
                float rowH = dp(ROW_DP);
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        dragIdx = index;
                        dragStartRaw = e.getRawY();
                        row.setElevation(dp(10));
                        row.setBackground(AppMenu.round(0xFF3A3A3A, dp(16)));
                        sv.requestDisallowInterceptTouchEvent(true);
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        if (dragIdx < 0) return true;
                        float dy = e.getRawY() - dragStartRaw;
                        dy = Math.max(-dragIdx * rowH, Math.min((n - 1 - dragIdx) * rowH, dy));
                        row.setTranslationY(dy);
                        int target = targetOf(dy, rowH, n);
                        for (int j = 0; j < n; j++) {
                            if (j == dragIdx) continue;
                            float shift = 0f;
                            if (dragIdx < target && j > dragIdx && j <= target) shift = -rowH;
                            else if (dragIdx > target && j >= target && j < dragIdx) shift = rowH;
                            selBox.getChildAt(j).animate().translationY(shift).setDuration(110).start();
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL: {
                        if (dragIdx < 0) return true;
                        float dy = e.getRawY() - dragStartRaw;
                        dy = Math.max(-dragIdx * rowH, Math.min((n - 1 - dragIdx) * rowH, dy));
                        int target = targetOf(dy, rowH, n);
                        int from = dragIdx;
                        dragIdx = -1;
                        sv.requestDisallowInterceptTouchEvent(false);
                        if (target != from && from < sel.size() && target < sel.size()) {
                            String moved = sel.remove(from);
                            sel.add(target, moved);
                        }
                        rebuild();
                        return true;
                    }
                    default:
                        return true;
                }
            }
        });
    }

    private int targetOf(float dy, float rowH, int n) {
        int t = Math.round(dragIdx + dy / rowH);
        return Math.max(0, Math.min(n - 1, t));
    }

    // ===================== Sort by usage =====================

    private void sortByUsage() {
        if (!ScreenTime.hasAccess(a)) {
            ScreenTime.accessSheet(a, null);
            return;
        }
        usage = ScreenTime.weekTotals(a);
        // Dherai use bhayeko mathi (sort stable: barabar bhaye pahilako order)
        Collections.sort(sel, new Comparator<String>() {
            @Override
            public int compare(String x, String y) {
                return Long.compare(use(y), use(x));
            }
        });
        rebuild();
        Toast.makeText(a, "Usage anusar milaiyo", Toast.LENGTH_SHORT).show();
    }

    // ===================== small views =====================

    /** Checkbox: khali square ya seto bharieko square ma tick. */
    static final class CheckBoxView extends View {
        private boolean on;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path tick = new Path();

        CheckBoxView(Activity a, boolean on) {
            super(a);
            this.on = on;
        }

        void set(boolean v) {
            on = v;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth();
            float h = getHeight();
            float r = w * 0.18f;
            if (on) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFFFFFFF);
                c.drawRoundRect(new RectF(0, 0, w, h), r, r, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(w * 0.11f);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setColor(0xFF111111);
                tick.reset();
                tick.moveTo(w * 0.22f, h * 0.52f);
                tick.lineTo(w * 0.42f, h * 0.72f);
                tick.lineTo(w * 0.78f, h * 0.30f);
                c.drawPath(tick, p);
            } else {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(w * 0.09f);
                p.setColor(0xFFEDEDED);
                float s = w * 0.045f;
                c.drawRoundRect(new RectF(s, s, w - s, h - s), r, r, p);
            }
        }
    }

    /** Drag handle: 2x2 bindu. */
    static final class DotsHandle extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        DotsHandle(Activity a) {
            super(a);
            p.setColor(0xFFEDEDED);
        }

        @Override
        protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float gap = AppMenu.dp(getContext(), 7);
            float r = AppMenu.dp(getContext(), 3);
            for (int i = -1; i <= 1; i += 2) {
                for (int j = -1; j <= 1; j += 2) {
                    c.drawCircle(cx + i * gap, cy + j * gap, r, p);
                }
            }
        }
    }
}
