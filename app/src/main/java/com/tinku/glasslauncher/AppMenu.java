package com.tinku.glasslauncher;

import android.app.Activity;
import android.content.Context;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;

/**
 * App ma long-press garda aaune dark menu.
 *  Main:   header (icon naam pencil, info) | Favorites | Folder | Hide ... | More | Tinku Settings
 *  More:   Edit Pop-Up | Screen Time | Set as Music App | (aru)
 *  Pencil: Rename | Change Icon (-> Original, Material, Sticker, Dots ...)
 * Sabai sub-sheet ma: tala tanda / Back / mathi ko thau thichda pachhadi (main menu) ma pharkancha.
 */
final class AppMenu {
    static final int CARD = 0xFF2C2C2C;
    static final int TXT = 0xFFEDEDED;
    static final int SUB = 0xFFB5B5B5;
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

    /** MainActivity le dine kam. */
    interface Host {
        void rename();
        void appInfo();
        void settings();
        /** Icon / folder / favourite jastai kura badliyo: screen refresh garnus. */
        void changed();
    }

    private final Activity a;
    private final ResolveInfo info;
    private final String pkg;
    private final String appName;
    private final Drawable headerIcon;
    private final List<Row> mainTop;
    private final List<Row> mainBottom;
    private final List<Row> extraMore;
    private final Host host;
    private SheetDialog current;

    AppMenu(Activity a, ResolveInfo info, String appName, Drawable headerIcon,
            List<Row> mainTop, List<Row> mainBottom, List<Row> extraMore, Host host) {
        this.a = a;
        this.info = info;
        this.pkg = info.activityInfo.packageName;
        this.appName = appName;
        this.headerIcon = headerIcon;
        this.mainTop = mainTop;
        this.mainBottom = mainBottom;
        this.extraMore = extraMore;
        this.host = host;
    }

    void show() {
        showMain();
    }

    // ===================== helpers (AppPopup / ScreenTime le pani use garchhan) =====================

    static int dp(Context a, int v) {
        return (int) (v * a.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable round(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(r);
        return g;
    }

    static LinearLayout box(Activity a) {
        LinearLayout b = new LinearLayout(a);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(a, 24), dp(a, 28), dp(a, 24), dp(a, 34));
        return b;
    }

    static TextView text(Activity a, CharSequence s, int sp, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    static TextView heading(Activity a, CharSequence s) {
        TextView t = text(a, s, 28, TXT);
        t.setPadding(dp(a, 2), 0, 0, dp(a, 18));
        return t;
    }

    static TextView label(Activity a, CharSequence s) {
        TextView t = text(a, s, 17, SUB);
        t.setPadding(dp(a, 6), dp(a, 18), 0, dp(a, 8));
        return t;
    }

    static View circleIcon(Activity a, Drawable d, boolean tint, int tintColor) {
        FrameLayout f = new FrameLayout(a);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(CIRCLE);
        f.setBackground(g);
        ImageView iv = new ImageView(a);
        iv.setImageDrawable(d);
        if (tint) iv.setColorFilter(tintColor, PorterDuff.Mode.SRC_IN);
        f.addView(iv, new FrameLayout.LayoutParams(dp(a, 24), dp(a, 24), Gravity.CENTER));
        return f;
    }

    static View circleIcon(Activity a, int res) {
        return circleIcon(a, a.getResources().getDrawable(res), true, CIRCLE_ICON);
    }

    static View circleGlyph(Activity a, int glyph) {
        return circleIcon(a, new Glyphs(glyph, CIRCLE_ICON), false, 0);
    }

    static LinearLayout card(Activity a, View lead, CharSequence title, CharSequence sub,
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
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tl.leftMargin = dp(a, 10);
            c.addView(trailing, tl);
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

    static TextView chevron(Activity a) {
        return text(a, "\u203A", 30, SUB);
    }

    static ImageView preview(Activity a, Drawable d, int sizeDp) {
        ImageView iv = new ImageView(a);
        iv.setImageDrawable(d);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(a, sizeDp), dp(a, sizeDp)));
        return iv;
    }

    static TextView pillButton(Activity a, String label, final Runnable click) {
        TextView t = text(a, label, 20, TXT);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable ob = new GradientDrawable();
        ob.setColor(CARD);
        ob.setStroke(dp(a, 2), 0xFF9A9A9A);
        ob.setCornerRadius(dp(a, 40));
        t.setBackground(ob);
        t.setPadding(dp(a, 20), dp(a, 20), dp(a, 20), dp(a, 20));
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                click.run();
            }
        });
        return t;
    }

    static LinearLayout.LayoutParams pillParams(Activity a) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(a, 24);
        lp.leftMargin = dp(a, 30);
        lp.rightMargin = dp(a, 30);
        return lp;
    }

    /** On/off toggle (off: dhusar track + kalo ghundi, on: neelo track + seto ghundi). */
    static final class ToggleView extends View {
        private boolean on;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        ToggleView(Activity a, boolean on) {
            super(a);
            this.on = on;
        }

        void set(boolean v) {
            on = v;
            invalidate();
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(dp(getContext(), 54), dp(getContext(), 32));
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth();
            float h = getHeight();
            p.setColor(on ? 0xFF4FC3F7 : 0xFFBDBDBD);
            c.drawRoundRect(new RectF(0, 0, w, h), h / 2f, h / 2f, p);
            p.setColor(on ? 0xFFFFFFFF : 0xFF1B1B1B);
            float r = h * 0.34f;
            c.drawCircle(on ? w - h / 2f : h / 2f, h / 2f, r, p);
        }
    }

    // ===================== 1. Main menu =====================

    private Runnable closeThen(final Runnable r) {
        return new Runnable() {
            @Override
            public void run() {
                current.dismiss();
                r.run();
            }
        };
    }

    private void showMain() {
        final LinearLayout b = box(a);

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
        pen.setImageDrawable(new Glyphs(Glyphs.PENCIL, SUB));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(a, 24), dp(a, 24));
        plp.leftMargin = dp(a, 14);
        pill.addView(pen, plp);
        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                current.dismiss();
                showEdit();
            }
        });
        header.addView(pill, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        header.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));

        View infoBtn = circleIcon(a, android.R.drawable.ic_menu_info_details);
        infoBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                current.dismiss();
                host.appInfo();
            }
        });
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(a, 56), dp(a, 56));
        ilp.leftMargin = dp(a, 14);
        header.addView(infoBtn, ilp);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.bottomMargin = dp(a, 18);
        b.addView(header, hp);

        // ---- main options: Favorites, Add to Folder, Hide ...
        for (Row r : mainTop) addRow(b, r);
        b.addView(card(a, circleGlyph(a, Glyphs.FOLDER), "Add to Folder", folderSub(), null,
            closeThen(new Runnable() {
                @Override
                public void run() {
                    showFolders();
                }
            })));
        for (Row r : mainBottom) addRow(b, r);

        // ---- More: dabda "More" line hatchha, ra tala ko 3 option dekhinchha
        final LinearLayout moreBox = new LinearLayout(a);
        moreBox.setOrientation(LinearLayout.VERTICAL);
        moreBox.setVisibility(View.GONE);
        LinearLayout.LayoutParams mbp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mbp.topMargin = dp(a, 14);

        moreBox.addView(card(a, circleGlyph(a, Glyphs.POPUP), "Edit " + appName + " Pop-Up",
            "Shows when you swipe right on " + appName, null, closeThen(new Runnable() {
                @Override
                public void run() {
                    AppPopup.edit(a, info, appName, new Runnable() {
                        @Override
                        public void run() {
                            showMain();
                        }
                    });
                }
            })));
        moreBox.addView(card(a, circleGlyph(a, Glyphs.HOURGLASS), "Screen Time", null, null,
            closeThen(new Runnable() {
                @Override
                public void run() {
                    ScreenTime.show(a, info, appName, new Runnable() {
                        @Override
                        public void run() {
                            showMain();
                        }
                    });
                }
            })));
        final ToggleView tg = new ToggleView(a, MusicStrip.isMusic(a, pkg));
        moreBox.addView(card(a, circleGlyph(a, Glyphs.MUSIC), "Set as Music App",
            "Music apps appear when headphones or speakers are connected", tg, new Runnable() {
                @Override
                public void run() {
                    boolean now = !MusicStrip.isMusic(a, pkg);
                    MusicStrip.setMusic(a, pkg, now);
                    tg.set(now);
                    host.changed();
                }
            }));
        for (Row r : extraMore) {
            moreBox.addView(card(a, circleIcon(a, r.icon), r.title, r.sub, null, rowAction(r)));
        }
        final LinearLayout moreCard = card(a, circleIcon(a, android.R.drawable.ic_menu_more),
            "More", null, arrowDown(), null);
        moreCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                moreCard.setVisibility(View.GONE);
                moreBox.setVisibility(View.VISIBLE);
            }
        });
        b.addView(moreCard);
        b.addView(moreBox, mbp);

        // ---- Tinku Settings
        View gap = new View(a);
        b.addView(gap, new LinearLayout.LayoutParams(1, dp(a, 14)));
        b.addView(card(a, circleIcon(a, android.R.drawable.ic_menu_preferences),
            "Tinku Settings", null, null, closeThen(new Runnable() {
                @Override
                public void run() {
                    host.settings();
                }
            })));

        current = new SheetDialog(a, b, 1f, null, false);
        current.open();
    }

    private ImageView arrowDown() {
        ImageView arrow = new ImageView(a);
        arrow.setImageResource(android.R.drawable.arrow_down_float);
        arrow.setColorFilter(SUB, PorterDuff.Mode.SRC_IN);
        return arrow;
    }

    private Runnable rowAction(final Row r) {
        return closeThen(r.action);
    }

    private void addRow(LinearLayout b, Row r) {
        b.addView(card(a, circleIcon(a, r.icon), r.title, r.sub, null, rowAction(r)));
    }

    private String folderSub() {
        StringBuilder sb = new StringBuilder();
        for (String n : Folders.names(a)) {
            if (Folders.contains(a, n, pkg)) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(n);
            }
        }
        return sb.length() == 0 ? null : "In: " + sb;
    }

    // ===================== 2. Pencil: Rename / Change Icon =====================

    private void showEdit() {
        LinearLayout b = box(a);
        b.addView(heading(a, appName));
        b.addView(card(a, circleGlyph(a, Glyphs.PENCIL), "Rename", null, chevron(a),
            closeThen(new Runnable() {
                @Override
                public void run() {
                    host.rename();
                }
            })));
        b.addView(card(a, circleIcon(a, android.R.drawable.ic_menu_gallery), "Change Icon", null,
            chevron(a), closeThen(new Runnable() {
                @Override
                public void run() {
                    showIcons();
                }
            })));
        current = new SheetDialog(a, b, 1f, new Runnable() {
            @Override
            public void run() {
                showMain();
            }
        }, false);
        current.open();
    }

    // ===================== 3. Change Icon: Original + styles =====================

    private void showIcons() {
        final String cur = AppAdapter.iconStyle(a, pkg);
        final String curKey = ("dot".equals(cur) || "diamond".equals(cur)) ? "dots" : cur;
        final int tone = AppAdapter.tone(a);
        LinearLayout b = box(a);
        TextView h = heading(a, "Change Icon of " + appName);
        // mathi ko heading thichda main menu ma pharkine
        h.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                current.back();
            }
        });
        b.addView(h);
        b.addView(label(a, "Icon styles"));

        b.addView(card(a, preview(a, info.loadIcon(a.getPackageManager()), 44), "Original", null,
            curKey.length() == 0 ? check() : chevron(a), closeThen(new Runnable() {
                @Override
                public void run() {
                    AppAdapter.setIconStyle(a, pkg, "", "app");
                    host.changed();
                }
            })));

        for (final String[] st : IconStyles.LIST) {
            final String key = st[0];
            Drawable pv = "dots".equals(key)
                ? new DotIconDrawable(false, AppAdapter.appColorOf(a, info))
                : IconStyles.make(a, info, key, tone);
            b.addView(card(a, preview(a, pv, 48), st[1], null,
                key.equals(curKey) ? check() : chevron(a), closeThen(new Runnable() {
                    @Override
                    public void run() {
                        if ("dots".equals(key)) {
                            showDots();
                        } else {
                            AppAdapter.setIconStyle(a, pkg, key, "app");
                            host.changed();
                        }
                    }
                })));
        }

        // Suru ma thorai option matra (aadha screen), mathi tanda pura dekhinchha
        current = new SheetDialog(a, b, 0.55f, new Runnable() {
            @Override
            public void run() {
                showMain();
            }
        }, false);
        current.open();
    }

    private TextView check() {
        return text(a, "\u2713", 24, TXT);
    }

    // ===================== 4. Dots: Shape + Colour =====================

    private void showDots() {
        final String[] shape = { "diamond".equals(AppAdapter.iconStyle(a, pkg)) ? "diamond" : "dot" };
        final String[] colour = { AppAdapter.iconColorMode(a, pkg) };
        final int appCol = AppAdapter.appColorOf(a, info);
        final int themeCol = AppAdapter.tone(a);

        LinearLayout b = box(a);
        TextView h = heading(a, "Choose Your Style");
        h.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                current.back();
            }
        });
        b.addView(h);

        final ImageView prev = new ImageView(a);
        b.addView(card(a, prev, appName, null, null, null));

        b.addView(label(a, "Shape"));
        final TextView rDot = text(a, "", 30, TXT);
        final TextView rDia = text(a, "", 30, TXT);
        final TextView rApp = text(a, "", 30, TXT);
        final TextView rTheme = text(a, "", 30, TXT);
        final Runnable upd = new Runnable() {
            @Override
            public void run() {
                int col = "theme".equals(colour[0]) ? themeCol : appCol;
                prev.setImageDrawable(new DotIconDrawable("diamond".equals(shape[0]), col));
                rDot.setText("dot".equals(shape[0]) ? "\u25C9" : "\u25CB");
                rDia.setText("diamond".equals(shape[0]) ? "\u25C9" : "\u25CB");
                rApp.setText("app".equals(colour[0]) ? "\u25C9" : "\u25CB");
                rTheme.setText("theme".equals(colour[0]) ? "\u25C9" : "\u25CB");
            }
        };
        b.addView(card(a, preview(a, new DotIconDrawable(false, 0xFF4FC3F7), 48), "Dot", null, rDot,
            new Runnable() {
                @Override
                public void run() {
                    shape[0] = "dot";
                    upd.run();
                }
            }));
        b.addView(card(a, preview(a, new DotIconDrawable(true, 0xFF4FC3F7), 48), "Diamond", null, rDia,
            new Runnable() {
                @Override
                public void run() {
                    shape[0] = "diamond";
                    upd.run();
                }
            }));

        b.addView(label(a, "Colour Palette"));
        b.addView(card(a, preview(a, new DotIconDrawable(false, appCol), 48), "App colours", null, rApp,
            new Runnable() {
                @Override
                public void run() {
                    colour[0] = "app";
                    upd.run();
                }
            }));
        b.addView(card(a, preview(a, new DotIconDrawable(false, themeCol), 48), "Theme colours", null, rTheme,
            new Runnable() {
                @Override
                public void run() {
                    colour[0] = "theme";
                    upd.run();
                }
            }));
        upd.run();

        b.addView(pillButton(a, "Apply", closeThen(new Runnable() {
            @Override
            public void run() {
                AppAdapter.setIconStyle(a, pkg, shape[0], colour[0]);
                host.changed();
            }
        })), pillParams(a));

        current = new SheetDialog(a, b, 1f, new Runnable() {
            @Override
            public void run() {
                showIcons();
            }
        }, false);
        current.open();
    }

    // ===================== 5. Add to Folder =====================

    private void showFolders() {
        LinearLayout b = box(a);
        TextView h = heading(a, "Add to Folder");
        h.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                current.back();
            }
        });
        b.addView(h);

        for (final String name : Folders.names(a)) {
            boolean in = Folders.contains(a, name, pkg);
            int n = Folders.apps(a, name).size();
            b.addView(card(a, circleGlyph(a, Glyphs.FOLDER), name, n + (n == 1 ? " app" : " apps"),
                in ? check() : null, closeThen(new Runnable() {
                    @Override
                    public void run() {
                        Folders.toggle(a, name, pkg);
                        host.changed();
                    }
                })));
        }
        b.addView(card(a, circleIcon(a, android.R.drawable.ic_menu_add), "New folder", null, null,
            closeThen(new Runnable() {
                @Override
                public void run() {
                    showNewFolder();
                }
            })));

        current = new SheetDialog(a, b, 1f, new Runnable() {
            @Override
            public void run() {
                showMain();
            }
        }, false);
        current.open();
    }

    private void showNewFolder() {
        LinearLayout b = box(a);
        b.addView(heading(a, "New folder"));
        final EditText input = new EditText(a);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setHint("Folder ko naam");
        input.setTextColor(TXT);
        input.setHintTextColor(SUB);
        input.setTextSize(20);
        input.setBackground(round(CARD, dp(a, 16)));
        input.setPadding(dp(a, 18), dp(a, 14), dp(a, 18), dp(a, 14));
        b.addView(input, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        b.addView(pillButton(a, "Create", new Runnable() {
            @Override
            public void run() {
                String name = input.getText().toString().trim();
                if (name.length() == 0) {
                    Toast.makeText(a, "Folder ko naam lekhnus", Toast.LENGTH_SHORT).show();
                    return;
                }
                current.dismiss();
                Folders.add(a, name, pkg);
                host.changed();
            }
        }), pillParams(a));
        current = new SheetDialog(a, b, 1f, new Runnable() {
            @Override
            public void run() {
                showFolders();
            }
        }, true);
        current.open();
    }
}
