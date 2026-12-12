package com.tinku.glasslauncher;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.List;

/** One long list: a big letter header followed by that letter's apps. */
public class DrawerAdapter extends BaseAdapter {

    public static class Row {
        public final String header;
        public final ResolveInfo app;

        private Row(String header, ResolveInfo app) {
            this.header = header;
            this.app = app;
        }

        public static Row header(String key) {
            return new Row(key, null);
        }

        public static Row app(ResolveInfo info) {
            return new Row(null, info);
        }
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_APP = 1;

    private final Context context;
    private final PackageManager pm;
    private final List<Row> rows;

    public DrawerAdapter(Context context, List<Row> rows) {
        this.context = context;
        this.pm = context.getPackageManager();
        this.rows = rows;
    }

    @Override
    public int getCount() {
        return rows.size();
    }

    @Override
    public Object getItem(int position) {
        return rows.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public int getViewTypeCount() {
        return 2;
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).header != null ? TYPE_HEADER : TYPE_APP;
    }

    @Override
    public boolean areAllItemsEnabled() {
        return false;
    }

    @Override
    public boolean isEnabled(int position) {
        return rows.get(position).app != null;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Row row = rows.get(position);
        if (row.header != null) {
            TextView tv;
            if (convertView instanceof TextView) {
                tv = (TextView) convertView;
            } else {
                tv = new TextView(context);
                tv.setTextColor(0x99FFFFFF);
                tv.setTextSize(44);
                tv.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
                tv.setGravity(Gravity.LEFT);
                float d = context.getResources().getDisplayMetrics().density;
                tv.setPadding(0, (int) (18 * d), 0, (int) (4 * d));
                tv.setLayoutParams(new AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            tv.setText(row.header);
            tv.setTextColor((AppAdapter.tone(context) & 0x00FFFFFF) | 0x99000000);
            return tv;
        }

        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.item_app_icon, parent, false);
        }
        ImageView icon = convertView.findViewById(R.id.imageViewAppIcon);
        TextView name = convertView.findViewById(R.id.textViewAppName);
        float dn = context.getResources().getDisplayMetrics().density;
        ViewGroup.LayoutParams ilp = icon.getLayoutParams();
        ilp.width = (int) (40 * dn);
        ilp.height = (int) (40 * dn);
        icon.setLayoutParams(ilp);
        name.setTextSize(17);
        name.setPadding((int) (14 * dn), 0, 0, 0);
        name.setSingleLine(false);
        name.setMaxLines(3);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        CharSequence label = AppAdapter.labelOf(context, row.app);
        android.service.notification.StatusBarNotification sbn =
            MediaNotifService.latest(row.app.activityInfo.packageName);
        if (sbn != null) {
            android.os.Bundle x = sbn.getNotification().extras;
            long min = Math.max(0, (System.currentTimeMillis() - sbn.getPostTime()) / 60000);
            CharSequence body = x.getCharSequence(android.app.Notification.EXTRA_TEXT);
            String more = x.getCharSequence(android.app.Notification.EXTRA_TITLE)
                + (body == null ? "" : "\n" + body.toString().replace('\n', ' '));
            android.text.SpannableString s = new android.text.SpannableString(label + " \u00b7 "
                + (min < 60 ? min + "m" : min / 60 + "h") + "\n" + more);
            s.setSpan(new android.text.style.RelativeSizeSpan(0.82f), s.length() - more.length(), s.length(), 0);
            label = s;
        }
        name.setText(label);
        name.setTextColor(AppAdapter.tone(context));
        icon.setImageDrawable(AppAdapter.iconOf(context, row.app));
        // Drawer ma app ko beech line (Settings > Drawer ma line on bhayo bhane matra)
        android.content.SharedPreferences sp = context.getSharedPreferences("tinku", Context.MODE_PRIVATE);
        if (sp.getBoolean("drawer_lines", false)) {
            int px = Math.max(1, Math.round(sp.getFloat("line_w", 2f) * dn));
            android.graphics.drawable.ColorDrawable line = new android.graphics.drawable.ColorDrawable(
                (AppAdapter.tone(context) & 0x00FFFFFF) | 0x33000000);
            android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[] { new android.graphics.drawable.ColorDrawable(0), line });
            ld.setLayerHeight(1, px);
            ld.setLayerGravity(1, Gravity.BOTTOM);
            convertView.setBackground(ld);
        } else {
            convertView.setBackground(null);
        }
        return convertView;
    }
}
