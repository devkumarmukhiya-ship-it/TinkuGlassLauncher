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
 * Home ko dosro page: mathi second sahit chalne ghadi, tala ubho thulo THURSDAY, tyo ko dahine
 * pattti notification ko list (icon + text). Left/right slide garera clock sanga badlinchha.
 */
public class DayPanel extends View {
    public static final int N_OFF = 0, N_NO_ACCESS = 1, N_LIST = 2;
    private static final int MAX_ROWS = 5;

    private final TextPaint big = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint small2 = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tiny = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint time = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF timeRect = new RectF();
    private float timeScale = 1f;
    private int timeColor = 0; // 0 = page ko rang
    private Runnable timeClick;
    private boolean onScreen = false;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!onScreen) return;
            invalidate();
            postDelayed(this, 1000 - System.currentTimeMillis() % 1000);
        }
    };
    private String text = "";
    private String dateText = "";
    private int color = Color.WHITE;
    private float dayScale = 1f;
    private float nScale = 1f;
    private int dayColor = 0; // 0 = page ko rang
    private int nColor = 0;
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

    public DayPanel(Context c) {
        super(c);
        big.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        small.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        small2.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tiny.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tiny.setLetterSpacing(0.12f);
        line.setStrokeCap(Paint.Cap.ROUND);
        time.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        time.setFontFeatureSettings("tnum");
        applySizes();
        setClickable(true);
    }

    private void applySizes() {
        big.setTextSize(sp(46) * dayScale);
        small.setTextSize(sp(13) * nScale);
        small2.setTextSize(sp(11) * nScale);
        tiny.setTextSize(sp(8) * dayScale);
        // time ko size page size bhanda chhuttai
        time.setTextSize(timeScale * TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 34,
            getResources().getDisplayMetrics()));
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

    /** ghadi ko size (0.5 - 2.5) ra rang (0 = page ko rang) */
    public void setTimeStyle(float s, int c) {
        timeScale = Math.max(0.5f, Math.min(2.5f, s));
        timeColor = c;
        applySizes();
        requestLayout();
        invalidate();
    }

    /** MONDAY (din ko naam) ko size (0.5 - 2) ra rang (0 = page ko rang) */
    public void setDayStyle(float s, int c) {
        dayScale = Math.max(0.5f, Math.min(2f, s));
        dayColor = c;
        applySizes();
        requestLayout();
        invalidate();
    }

    /** notification list ko size (0.6 - 2) ra rang (0 = page ko rang) */
    public void setNotifStyle(float s, int c) {
        nScale = Math.max(0.6f, Math.min(2f, s));
        nColor = c;
        applySizes();
        requestLayout();
        invalidate();
    }

    private int dc() {
        return dayColor != 0 ? dayColor : color;
    }

    private int nc() {
        return nColor != 0 ? nColor : color;
    }

    public void setOnTimeClick(Runnable r) {
        timeClick = r;
    }

    /** page dekhiyeko bela matra second chalne */
    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        onScreen = isVisible;
        removeCallbacks(tick);
        if (isVisible) post(tick);
    }

    public void setNotifs(int m, List<StatusBarNotification> list) {
        mode = m;
        notifs = list == null ? new ArrayList<StatusBarNotification>() : list;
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

    private float height(Paint p) {
        Paint.FontMetrics fm = p.getFontMetrics();
        return fm.descent - fm.ascent;
    }

    private String timeText() {
        String f = android.text.format.DateFormat.is24HourFormat(getContext()) ? "HH:mm:ss" : "h:mm:ss";
        return new java.text.SimpleDateFormat(f, java.util.Locale.ENGLISH).format(new java.util.Date());
    }

    /** mathi ko ghadi le linay ucchai */
    float headerH() {
        return height(time) + dp(8);
    }

    private float col2X() {
        return dp(22);
    }

    private float col3X() {
        return col2X() + thick() + dp(10);
    }

    private float iconSize() {
        return dp(30) * nScale;
    }

    private float rowH() {
        return Math.max(iconSize(), height(small) + height(small2)) + dp(3);
    }

    /** notification line ko chaudai: screen bhanda bahira najaos (dahine A-Z bar lai jaga) */
    private float rowW() {
        float screen = getResources().getDisplayMetrics().widthPixels;
        float room = screen - col3X() - dp(70);
        return Math.max(dp(110), Math.min(dp(230) * nScale, room));
    }

    private int rows() {
        return mode == N_LIST ? Math.min(MAX_ROWS, notifs.size()) : 0;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        float w = col3X() + (mode == N_OFF ? 0f : rowW()) + dp(4);
        w = Math.max(w, time.measureText("88:88:88") + dp(8));
        float h = headerH() + Math.max(textLen(), rows() * rowH()) + dp(4);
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
        p.setColor(dc());
        p.setAlpha(alpha);
        String t = TextUtils.ellipsize(s, p, len, TextUtils.TruncateAt.END).toString();
        c.save();
        c.translate(x, bottom);
        c.rotate(-90);
        c.drawText(t, 0, -p.getFontMetrics().ascent, p);
        c.restore();
    }

    private void flat(Canvas c, String s, TextPaint p, float x, float top, float width, int alpha) {
        p.setColor(nc());
        p.setAlpha(alpha);
        String t = TextUtils.ellipsize(s, p, width, TextUtils.TruncateAt.END).toString();
        c.drawText(t, x, top - p.getFontMetrics().ascent, p);
    }

    // ---------- draw ----------
    @Override
    protected void onDraw(Canvas canvas) {
        float len = textLen();
        float top = headerH();
        float bottom = top + len + dp(2);

        // mathi: ghanta : minute : second
        String now = timeText();
        time.setColor(timeColor != 0 ? timeColor : color);
        canvas.drawText(now, dp(3), -time.getFontMetrics().ascent, time);
        timeRect.set(0, 0, dp(6) + time.measureText(now), top);

        // ubho thulo din
        big.setColor(dc());
        canvas.save();
        canvas.translate(col2X(), bottom);
        canvas.rotate(-90);
        canvas.drawText(text, 0, -big.getFontMetrics().ascent, big);
        canvas.restore();

        // sano rekha + miti (bayan tira)
        line.setColor(dc());
        line.setAlpha(150);
        line.setStrokeWidth(dp(1.2f));
        canvas.drawLine(dp(3), top + dp(2), dp(3), bottom, line);
        rot(canvas, dateText, tiny, dp(8), bottom, len, 200);

        // notification list: MONDAY ko dahine, favourites jastai icon + naam, satekai
        hitRects.clear();
        hitPis.clear();
        accessRect.setEmpty();
        float x = col3X();
        float w = rowW();
        float y = top + dp(2);
        if (mode == N_NO_ACCESS) {
            flat(canvas, "Tap to allow notification access", small, x, y, w, 210);
            accessRect.set(x, y, x + w, y + rowH());
        } else if (mode == N_LIST && notifs.isEmpty()) {
            flat(canvas, "No new notifications", small, x, y, w, 150);
        } else if (mode == N_LIST) {
            int sz = (int) iconSize();
            float tx = x + sz + dp(8);
            float tw = w - sz - dp(8);
            for (int i = 0; i < rows(); i++) {
                StatusBarNotification s = notifs.get(i);
                Notification nt = s.getNotification();
                if (nt == null || nt.extras == null) continue;
                CharSequence title = nt.extras.getCharSequence(Notification.EXTRA_TITLE);
                CharSequence body = nt.extras.getCharSequence(Notification.EXTRA_TEXT);
                boolean two = body != null && body.length() > 0;

                Drawable d = icon(s.getPackageName());
                if (d != null) {
                    d.setBounds(0, 0, sz, sz);
                    canvas.save();
                    canvas.translate(x, y + (rowH() - sz) / 2f);
                    d.draw(canvas);
                    canvas.restore();
                }
                float block = height(small) + (two ? height(small2) : 0f);
                float ty = y + (rowH() - block) / 2f;
                String l1 = appLabel(s.getPackageName()) + (title != null ? "  \u00b7  " + title : "");
                flat(canvas, l1, small, tx, ty, tw, 255);
                if (two) {
                    flat(canvas, body.toString().replace('\n', ' '), small2, tx, ty + height(small), tw, 175);
                }
                hitRects.add(new RectF(x, y, x + w, y + rowH()));
                hitPis.add(nt.contentIntent);
                y += rowH();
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
                if (timeClick != null && timeRect.contains(e.getX(), e.getY())) {
                    timeClick.run();
                    return true;
                }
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
