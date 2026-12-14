package com.tinku.glasslauncher;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.service.notification.StatusBarNotification;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Home ko dosro page: ubho thulo THURSDAY, tyo ko dahine pattti sano ubho notification text,
 * tala ma notification gareko app ko icon. Left/right slide garera clock sanga badlinchha.
 */
public class DayPanel extends View {
    public static final int N_OFF = 0, N_NO_ACCESS = 1, N_LIST = 2;
    private static final int MAX_TEXT = 3;

    private final TextPaint big = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint small2 = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tiny = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String text = "";
    private String dateText = "";
    private int color = Color.WHITE;
    private int mode = N_OFF;
    private List<StatusBarNotification> notifs = new ArrayList<StatusBarNotification>();
    private final Map<String, Drawable> iconCache = new HashMap<String, Drawable>();
    private final Map<String, String> labelCache = new HashMap<String, String>();
    private final List<RectF> hitRects = new ArrayList<RectF>();
    private final List<PendingIntent> hitPis = new ArrayList<PendingIntent>();
    private final RectF accessRect = new RectF();
    private float downX;
    private float downY;
    private float scale = 1f;
    private final List<String> iconPkgs = new ArrayList<String>();
    private final List<PendingIntent> iconPis = new ArrayList<PendingIntent>();

    public DayPanel(Context c) {
        super(c);
        big.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        small.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        small2.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tiny.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tiny.setLetterSpacing(0.12f);
        line.setStrokeCap(Paint.Cap.ROUND);
        applySizes();
        setClickable(true);
    }

    private void applySizes() {
        big.setTextSize(sp(46));
        small.setTextSize(sp(10));
        small2.setTextSize(sp(10));
        tiny.setTextSize(sp(8));
    }

    /** THURSDAY page ko size (0.5 - 1.6) */
    public void setScale(float s) {
        float n = Math.max(0.4f, Math.min(2f, s));
        if (Math.abs(n - scale) < 0.001f) return;
        scale = n;
        applySizes();
        requestLayout();
        invalidate();
    }

    private float dp(float v) {
        return scale * TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private float sp(float v) {
        return scale * TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }

    public void setDay(String s) {
        text = s == null ? "" : s;
        requestLayout();
        invalidate();
    }

    public void setDate(String s) {
        dateText = s == null ? "" : s;
        invalidate();
    }

    public void setColor(int c) {
        color = c;
        invalidate();
    }

    public void setNotifs(int m, List<StatusBarNotification> list) {
        mode = m;
        notifs = list == null ? new ArrayList<StatusBarNotification>() : list;
        iconPkgs.clear();
        iconPis.clear();
        for (int i = 0; i < notifs.size(); i++) {
            StatusBarNotification sn = notifs.get(i);
            if (iconPkgs.contains(sn.getPackageName())) continue;
            iconPkgs.add(sn.getPackageName());
            Notification nt = sn.getNotification();
            iconPis.add(nt == null ? null : nt.contentIntent);
        }
        requestLayout();
        invalidate();
    }

    // ---------- measure ----------
    private float textLen() {
        return big.measureText(text);
    }

    private float thick() {
        Paint.FontMetrics fm = big.getFontMetrics();
        return fm.descent - fm.ascent;
    }

    private float lineH() {
        Paint.FontMetrics fm = small.getFontMetrics();
        return fm.descent - fm.ascent;
    }

    private float col2X() {
        return dp(22);
    }

    private float col3X() {
        return col2X() + thick() + dp(10);
    }

    private float blockW() {
        return 2 * lineH() + dp(2);
    }

    private int blocks() {
        if (mode == N_OFF) return 0;
        if (mode == N_NO_ACCESS) return 1;
        return Math.max(1, Math.min(MAX_TEXT, notifs.size()));
    }

    private float notifW() {
        int n = blocks();
        return n == 0 ? 0f : n * blockW() + (n - 1) * dp(8);
    }

    private boolean hasIcons() {
        return mode == N_LIST && !iconPkgs.isEmpty();
    }

    private static final int ICON_COLS = 4;

    private int iconRows() {
        return hasIcons() ? (iconPkgs.size() + ICON_COLS - 1) / ICON_COLS : 0;
    }

    private float iconCell() {
        return dp(28);
    }

    /** icon haru ko tala-dahine (MONDAY ko dahine) ko area ko ucchai */
    private float iconAreaH() {
        return iconRows() * iconCell();
    }

    /** notification text ko lagi mathi ko area (nilo kotha): icon area bhanda mathi matra */
    private float textRegion() {
        float r = textLen() - (hasIcons() ? iconAreaH() + dp(10) : 0f);
        return Math.max(dp(110), r);
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        float w = col3X() + notifW() + dp(4);
        if (hasIcons()) {
            w = Math.max(w, col3X() + Math.min(ICON_COLS, iconPkgs.size()) * iconCell() + dp(4));
        }
        float h = Math.max(textLen(), textRegion() + (hasIcons() ? iconAreaH() + dp(10) : 0f)) + dp(4);
        setMeasuredDimension((int) Math.ceil(w), (int) Math.ceil(h));
    }

    // ---------- helpers ----------
    private String appLabel(String pkg) {
        String s = labelCache.get(pkg);
        if (s != null) return s;
        s = pkg;
        try {
            PackageManager pm = getContext().getPackageManager();
            s = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Throwable e) {
            // package ko naam nai
        }
        labelCache.put(pkg, s);
        return s;
    }

    private Drawable icon(String pkg) {
        Drawable d = iconCache.get(pkg);
        if (d != null) return d;
        try {
            d = getContext().getPackageManager().getApplicationIcon(pkg);
        } catch (Throwable e) {
            d = null;
        }
        if (d != null) iconCache.put(pkg, d);
        return d;
    }

    private void rot(Canvas c, String s, TextPaint p, float x, float bottom, float len, int alpha) {
        p.setColor(color);
        p.setAlpha(alpha);
        String t = TextUtils.ellipsize(s, p, len, TextUtils.TruncateAt.END).toString();
        c.save();
        c.translate(x, bottom);
        c.rotate(-90);
        c.drawText(t, 0, -p.getFontMetrics().ascent, p);
        c.restore();
    }

    // ---------- draw ----------
    @Override
    protected void onDraw(Canvas canvas) {
        float len = textLen();
        float bottom = len + dp(2);

        // ubho thulo din
        big.setColor(color);
        canvas.save();
        canvas.translate(col2X(), bottom);
        canvas.rotate(-90);
        canvas.drawText(text, 0, -big.getFontMetrics().ascent, big);
        canvas.restore();

        // sano rekha + miti (bayan tira)
        line.setColor(color);
        line.setAlpha(150);
        line.setStrokeWidth(dp(1.2f));
        canvas.drawLine(dp(3), dp(2), dp(3), bottom, line);
        rot(canvas, dateText, tiny, dp(8), bottom, len, 200);

        // notification text: MONDAY ko dahine, mathi ko (nilo) kotha bhitra matra, ubho
        hitRects.clear();
        hitPis.clear();
        accessRect.setEmpty();
        float x = col3X();
        float bw = blockW();
        float tReg = textRegion();
        float tBottom = tReg + dp(2);
        if (mode == N_NO_ACCESS) {
            rot(canvas, "Tap to allow notification access", small, x, tBottom, tReg, 210);
            accessRect.set(x, tBottom - tReg, x + bw, tBottom);
        } else if (mode == N_LIST) {
            if (notifs.isEmpty()) {
                rot(canvas, "No new notifications", small, x, tBottom, tReg, 150);
            } else {
                int n = Math.min(MAX_TEXT, notifs.size());
                for (int i = 0; i < n; i++) {
                    StatusBarNotification s = notifs.get(i);
                    Notification nt = s.getNotification();
                    if (nt == null || nt.extras == null) continue;
                    CharSequence title = nt.extras.getCharSequence(Notification.EXTRA_TITLE);
                    CharSequence body = nt.extras.getCharSequence(Notification.EXTRA_TEXT);
                    String l1 = appLabel(s.getPackageName()).toUpperCase(java.util.Locale.getDefault())
                        + (title != null ? "  \u00b7  " + title : "");
                    rot(canvas, l1, small, x, tBottom, tReg, 255);
                    if (body != null && body.length() > 0) {
                        rot(canvas, body.toString(), small2, x + lineH() + dp(2), tBottom, tReg, 175);
                    }
                    hitRects.add(new RectF(x, tBottom - tReg, x + bw, tBottom));
                    hitPis.add(nt.contentIntent);
                    x += bw + dp(8);
                }
            }
        }

        // notification gareka app ko icon: tala dahine (rato kotha), MONDAY ko tala ko barabar
        if (hasIcons()) {
            int sz = (int) dp(22);
            float cell = iconCell();
            for (int i = 0; i < iconPkgs.size(); i++) {
                Drawable d = icon(iconPkgs.get(i));
                if (d == null) continue;
                int col = i % ICON_COLS;
                int row = i / ICON_COLS;
                float ix = col3X() + col * cell;
                float iy = bottom - (row + 1) * cell + (cell - sz) / 2f;
                d.setBounds(0, 0, sz, sz);
                canvas.save();
                canvas.translate(ix, iy);
                d.draw(canvas);
                canvas.restore();
                hitRects.add(new RectF(ix, iy, ix + sz, iy + sz));
                hitPis.add(iconPis.get(i));
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                return true;
            case MotionEvent.ACTION_UP: {
                int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (Math.abs(e.getX() - downX) > slop || Math.abs(e.getY() - downY) > slop) return true;
                for (int i = 0; i < hitRects.size(); i++) {
                    if (hitRects.get(i).contains(e.getX(), e.getY())) {
                        PendingIntent pi = hitPis.get(i);
                        try {
                            if (pi != null) pi.send();
                        } catch (Throwable t) {
                            // intent chalena
                        }
                        return true;
                    }
                }
                if (mode == N_NO_ACCESS && accessRect.contains(e.getX(), e.getY())) {
                    try {
                        getContext().startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (Throwable t) {
                        // settings khulena
                    }
                    return true;
                }
                performClick();
                return true;
            }
            default:
                return true;
        }
    }
}
