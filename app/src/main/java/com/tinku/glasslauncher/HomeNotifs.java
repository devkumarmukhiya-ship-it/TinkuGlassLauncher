package com.tinku.glasslauncher;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.service.notification.StatusBarNotification;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/** Home screen ko mathi aadha bhag ma: bichar bhayeka notification haru (app, title, text). */
public class HomeNotifs extends LinearLayout {

    public HomeNotifs(Context c) {
        super(c);
        setOrientation(VERTICAL);
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private TextView line(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(getContext());
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return t;
    }

    /**
     * @param hasAccess  notification access diyeko chha ki chhaina
     * @param maxRows    kati line ko jaga chha
     * @param color      main text ko rang
     */
    public void refresh(boolean hasAccess, int maxRows, int color) {
        removeAllViews();
        int soft = (color & 0x00FFFFFF) | 0xB3000000;
        if (!hasAccess) {
            TextView t = line("Tap to allow notification access", 12, soft, false);
            t.setPadding(0, (int) dp(4), 0, (int) dp(4));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        getContext().startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (Throwable e) {
                        // settings khulena
                    }
                }
            });
            addView(t);
            return;
        }
        if (maxRows < 1) return;
        List<StatusBarNotification> list = MediaNotifService.recent(maxRows);
        PackageManager pm = getContext().getPackageManager();
        for (int i = 0; i < list.size(); i++) {
            StatusBarNotification sbn = list.get(i);
            Notification n = sbn.getNotification();
            if (n == null || n.extras == null) continue;
            String app = sbn.getPackageName();
            try {
                app = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(sbn.getPackageName(), 0)));
            } catch (Throwable e) {
                // package ko naam nai dekhaune
            }
            CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence text = n.extras.getCharSequence(Notification.EXTRA_TEXT);
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(VERTICAL);
            row.setPadding(0, (int) dp(4), 0, (int) dp(4));
            row.addView(line(app.toUpperCase(java.util.Locale.getDefault()) + (title != null ? "  \u00b7  " + title : ""),
                12, color, true));
            if (text != null && text.length() > 0) row.addView(line(text.toString(), 12, soft, false));
            final PendingIntent pi = n.contentIntent;
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        if (pi != null) pi.send();
                    } catch (Throwable e) {
                        // intent chalena
                    }
                }
            });
            addView(row);
        }
    }
}
