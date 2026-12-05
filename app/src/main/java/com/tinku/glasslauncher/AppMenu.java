package com.tinku.glasslauncher;

import android.app.Activity;
import android.app.Dialog;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/**
 * App ma long-press garda aaune dark bottom-sheet menu:
 * header (icon + naam + pencil + info), main options, "More", Settings.
 * Pencil -> Rename / Change Icon -> Original / Dots -> Shape + Colour.
 */
final class AppMenu {
    private static final int BG = 0xFF121212;
    private static final int CARD = 0xFF2C2C2C;
    private static final int TXT = 0xFFEDEDED;
    private static final int SUB = 0xFFB5B5B5;
    private static final int CIRCLE = 0xFFBDBDBD;
    private static final int CIRCLE_ICON = 0xFF2A2A2A;

    /** Menu ko ek line. */
    static final class Row {
        final String title;
        final String sub;
        final int icon;
        final Runnable action;

        Row(String title, String sub, int icon, Runnable action) {
            this.title = title;
            this.sub = sub;
            this.icon = icon;
            this.action = action;
        }
    }

    private AppMenu() {}

    private static int dp(Activity a, int v) {
        return (int) (v * a.getResources().getDisplayMetrics().density);
    }

    private static GradientDrawable round(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(r);
        return g;
    }

    private static Dialog newSheet(Activity a, View content) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView sv = new ScrollView(a);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(BG);
        float r = dp(a, 28);
        bg.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        sv.setBackground(bg);
        sv.addView(content);
        d.setContentView(sv);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.setGravity(Gravity.BOTTOM);
        return d;
    }

    private static void open(Activity a, Dialog d) {
        d.show();
        FontKit.apply(a, d.getWindow().getDecorView(), FontKit.ALL);
    }

    private static LinearLayout box(Activity a) {
        LinearLayout b = new LinearLayout(a);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(a, 24), dp(a, 28), dp(a, 24), dp(a, 34));
        return b;
    }

    private static TextView text(Activity a, CharSequence s, int sp, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private static TextView heading(Activity a, CharSequence s) {
        TextView t = text(a, s, 28, TXT);
        t.setPadding(dp(a, 2), 0, 0, dp(a, 18));
        return t;
    }

    private static TextView label(Activity a, CharSequence s) {
        TextView t = text(a, s, 17, SUB);
        t.setPadding(dp(a, 6), dp(a, 18), 0, dp(a, 8));
        return t;
    }

    private static View circleIcon(Activity a, int res) {
        FrameLayout f = new FrameLayout(a);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(CIRCLE);
        f.setBackground(g);
        ImageView iv = new ImageView(a);
        iv.setImageResource(res);
        iv.setColorFilter(CIRCLE_ICON, PorterDuff.Mode.SRC_IN);
        f.addView(iv, new FrameLayout.LayoutParams(dp(a, 24), dp(a, 24), Gravity.CENTER));
        return f;
    }

    /** Dark card: [lead] title/sub [trailing]. */
    private static LinearLayout card(Activity a, View lead, CharSequence title, CharSequence sub,
                                     View trailing, final Runnable click) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(a, 18), dp(a, 15), dp(a, 18), dp(a, 15));
        c.setBackground(round(CARD, dp(a, 18)));
        if (lead != null) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(a, 48), dp(a, 48));
            lp.rightMargin = dp(a, 16);
            c.addView(lead, lp);
        }
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(a, title, 19, TXT));
        if (sub != null && sub.length() > 0) {
            TextView s = text(a, sub, 15, SUB);
            s.setPadding(0, dp(a, 3), 0, 0);
            col.addView(s);
        }
        c.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (trailing != null) {
            c.addView(trailing, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (click != null) {
            c.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    click.run();
                }
            });
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(a, 10);
        c.setLayoutParams(lp);
        return c;
    }

    private static TextView chevron(Activity a) {
        return text(a, "\u203A", 30, SUB);
    }

    private static ImageView preview(Activity a, Drawable d, int sizeDp) {
        ImageView iv = new ImageView(a);
        iv.setImageDrawable(d);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(a, sizeDp), dp(a, sizeDp)));
        return iv;
    }

    // ===================== 1. Main menu =====================

    static void show(final Activity a, final ResolveInfo info, Drawable headerIcon,
                     final String appName, List<Row> main, List<Row> more,
                     final Runnable onRename, final Runnable onInfo,
                     final Runnable onSettings, final Runnable onIconChanged) {
        final LinearLayout b = box(a);
        final Dialog[] dd = new Dialog[1];

        // ---- header: [icon naam pencil]   (i)
        LinearLayout header = new LinearLayout(a);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout pill = new LinearLayout(a);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(a, 14), dp(a, 10), dp(a, 18), dp(a, 10));
        pill.setBackground(round(CARD, dp(a, 22)));
        ImageView hi = new ImageView(a);
        hi.setImageDrawable(headerIcon);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(a, 40), dp(a, 40));
        hlp.rightMargin = dp(a, 14);
        pill.addView(hi, hlp);
        TextView nm = text(a, appName, 24, TXT);
        nm.setSingleLine(true);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        pill.addView(nm, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ImageView pen = new ImageView(a);
        pen.setImageResource(android.R.drawable.ic_menu_edit);
        pen.setColorFilter(SUB, PorterDuff.Mode.SRC_IN);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(a, 24), dp(a, 24));
        plp.leftMargin = dp(a, 14);
        pill.addView(pen, plp);
        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dd[0].dismiss();
                showEdit(a, info, appName, onRename, onIconChanged);
            }
        });
        header.addView(pill, new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        View infoBtn = circleIcon(a, android.R.drawable.ic_menu_info_details);
        infoBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dd[0].dismiss();
                onInfo.run();
            }
        });
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(a, 56), dp(a, 56));
        ilp.leftMargin = dp(a, 14);
        header.addView(infoBtn, ilp);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.bottomMargin = dp(a, 18);
        b.addView(header, hp);

        // ---- main options
        for (final Row r : main) {
            b.addView(card(a, circleIcon(a, r.icon), r.title, r.sub, null, new Runnable() {
                @Override
                public void run() {
                    dd[0].dismiss();
                    r.action.run();
                }
            }));
        }

        // ---- More (expand / collapse)
        if (more != null && !more.isEmpty()) {
            final LinearLayout moreBox = new LinearLayout(a);
            moreBox.setOrientation(LinearLayout.VERTICAL);
            moreBox.setVisibility(View.GONE);
            for (final Row r : more) {
                moreBox.addView(card(a, circleIcon(a, r.icon), r.title, r.sub, null, new Runnable() {
                    @Override
                    public void run() {
                        dd[0].dismiss();
                        r.action.run();
                    }
                }));
            }
            final ImageView arrow = new ImageView(a);
            arrow.setImageResource(android.R.drawable.arrow_down_float);
            arrow.setColorFilter(SUB, PorterDuff.Mode.SRC_IN);
            LinearLayout moreCard = card(a, circleIcon(a, android.R.drawable.ic_menu_more),
                "More", null, arrow, null);
            moreCard.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    boolean open = moreBox.getVisibility() != View.VISIBLE;
                    moreBox.setVisibility(open ? View.VISIBLE : View.GONE);
                    arrow.animate().rotation(open ? 180f : 0f).setDuration(180).start();
                }
            });
            b.addView(moreCard);
            b.addView(moreBox);
        }

        // ---- Tinku Settings
        View gap = new View(a);
        b.addView(gap, new LinearLayout.LayoutParams(1, dp(a, 14)));
        b.addView(card(a, circleIcon(a, android.R.drawable.ic_menu_preferences),
            "Tinku Settings", null, null, new Runnable() {
                @Override
                public void run() {
                    dd[0].dismiss();
                    onSettings.run();
                }
            }));

        dd[0] = newSheet(a, b);
        open(a, dd[0]);
    }

    // ===================== 2. Pencil: Rename / Change Icon =====================

    private static void showEdit(final Activity a, final ResolveInfo info, final String appName,
                                 final Runnable onRename, final Runnable onIconChanged) {
        LinearLayout b = box(a);
        b.addView(heading(a, appName));
        final Dialog[] dd = new Dialog[1];
        b.addView(card(a, circleIcon(a, android.R.drawable.ic_menu_edit), "Rename", null,
            chevron(a), new Runnable() {
                @Override
                public void run() {
                    dd[0].dismiss();
                    onRename.run();
                }
            }));
        b.addView(card(a, circleIcon(a, android.R.drawable.ic_menu_gallery), "Change Icon", null,
            chevron(a), new Runnable() {
                @Override
                public void run() {
                    dd[0].dismiss();
                    showIcons(a, info, appName, onIconChanged);
                }
            }));
        dd[0] = newSheet(a, b);
        open(a, dd[0]);
    }

    // ===================== 3. Change Icon: Original / Dots =====================

    private static void showIcons(final Activity a, final ResolveInfo info, final String appName,
                                  final Runnable onChanged) {
        final String pkg = info.activityInfo.packageName;
        final String cur = AppAdapter.iconStyle(a, pkg);
        LinearLayout b = box(a);
        b.addView(heading(a, "Change Icon of " + appName));
        b.addView(label(a, "Icon styles"));
        final Dialog[] dd = new Dialog[1];

        TextView tick1 = cur.length() == 0 ? text(a, "\u2713", 24, TXT) : null;
        b.addView(card(a, preview(a, info.loadIcon(a.getPackageManager()), 44), "Original", null,
            tick1, new Runnable() {
                @Override
                public void run() {
                    AppAdapter.setIconStyle(a, pkg, "", "app");
                    dd[0].dismiss();
                    onChanged.run();
                }
            }));

        TextView tick2 = cur.length() > 0 ? text(a, "\u2713", 24, TXT) : chevronOrNull(a);
        b.addView(card(a, preview(a, new DotIconDrawable(false, 0xFF4FC3F7), 44), "Dots", null,
            tick2, new Runnable() {
                @Override
                public void run() {
                    dd[0].dismiss();
                    showDots(a, info, appName, onChanged);
                }
            }));

        dd[0] = newSheet(a, b);
        open(a, dd[0]);
    }

    private static TextView chevronOrNull(Activity a) {
        return chevron(a);
    }

    // ===================== 4. Dots: Shape + Colour =====================

    private static void showDots(final Activity a, final ResolveInfo info, final String appName,
                                 final Runnable onChanged) {
        final String pkg = info.activityInfo.packageName;
        final String[] shape = { "diamond".equals(AppAdapter.iconStyle(a, pkg)) ? "diamond" : "dot" };
        final String[] colour = { AppAdapter.iconColorMode(a, pkg) };
        final int appCol = AppAdapter.appColorOf(a, info);
        final int themeCol = AppAdapter.tone(a);

        LinearLayout b = box(a);
        b.addView(heading(a, "Choose Your Style"));

        // live preview
        final ImageView prev = new ImageView(a);
        prev.setLayoutParams(new LinearLayout.LayoutParams(dp(a, 48), dp(a, 48)));
        b.addView(card(a, prev, appName, null, null, null));

        b.addView(label(a, "Shape"));
        final TextView rDot = text(a, "", 30, TXT);
        final TextView rDia = text(a, "", 30, TXT);
        b.addView(card(a, preview(a, new DotIconDrawable(false, 0xFF4FC3F7), 48), "Dot", null, rDot,
            new Runnable() {
                @Override
                public void run() {
                    shape[0] = "dot";
                    refreshPreview(a, prev, shape, colour, appCol, themeCol, rDot, rDia, null, null);
                }
            }));
        b.addView(card(a, preview(a, new DotIconDrawable(true, 0xFF4FC3F7), 48), "Diamond", null, rDia,
            new Runnable() {
                @Override
                public void run() {
                    shape[0] = "diamond";
                    refreshPreview(a, prev, shape, colour, appCol, themeCol, rDot, rDia, null, null);
                }
            }));

        b.addView(label(a, "Colour Palette"));
        final TextView rApp = text(a, "", 30, TXT);
        final TextView rTheme = text(a, "", 30, TXT);
        b.addView(card(a, preview(a, new DotIconDrawable(false, appCol), 48), "App colours", null, rApp,
            new Runnable() {
                @Override
                public void run() {
                    colour[0] = "app";
                    refreshPreview(a, prev, shape, colour, appCol, themeCol, rDot, rDia, rApp, rTheme);
                }
            }));
        b.addView(card(a, preview(a, new DotIconDrawable(false, themeCol), 48), "Theme colours", null, rTheme,
            new Runnable() {
                @Override
                public void run() {
                    colour[0] = "theme";
                    refreshPreview(a, prev, shape, colour, appCol, themeCol, rDot, rDia, rApp, rTheme);
                }
            }));
        refreshPreview(a, prev, shape, colour, appCol, themeCol, rDot, rDia, rApp, rTheme);

        final Dialog[] dd = new Dialog[1];
        TextView apply = text(a, "Apply", 20, TXT);
        apply.setGravity(Gravity.CENTER);
        apply.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable ob = new GradientDrawable();
        ob.setColor(0xFF2C2C2C);
        ob.setStroke(dp(a, 2), 0xFF9A9A9A);
        ob.setCornerRadius(dp(a, 40));
        apply.setBackground(ob);
        apply.setPadding(dp(a, 20), dp(a, 20), dp(a, 20), dp(a, 20));
        apply.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppAdapter.setIconStyle(a, pkg, shape[0], colour[0]);
                dd[0].dismiss();
                onChanged.run();
            }
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = dp(a, 26);
        alp.leftMargin = dp(a, 30);
        alp.rightMargin = dp(a, 30);
        b.addView(apply, alp);

        dd[0] = newSheet(a, b);
        open(a, dd[0]);
    }

    /** Preview badlne ra radio (selected = filled) update garne. null bhaye skip. */
    private static void refreshPreview(Activity a, ImageView prev, String[] shape, String[] colour,
                                       int appCol, int themeCol, TextView rDot, TextView rDia,
                                       TextView rApp, TextView rTheme) {
        int col = "theme".equals(colour[0]) ? themeCol : appCol;
        prev.setImageDrawable(new DotIconDrawable("diamond".equals(shape[0]), col));
        rDot.setText("dot".equals(shape[0]) ? "\u25C9" : "\u25CB");
        rDia.setText("diamond".equals(shape[0]) ? "\u25C9" : "\u25CB");
        if (rApp != null) rApp.setText("app".equals(colour[0]) ? "\u25C9" : "\u25CB");
        if (rTheme != null) rTheme.setText("theme".equals(colour[0]) ? "\u25C9" : "\u25CB");
    }
}
