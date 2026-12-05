package com.tinku.glasslauncher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.util.HashSet;
import java.util.Set;

/** Headphone / Bluetooth speaker jodda, "Music app" banayeka app haru home ma dekhaune. */
final class MusicStrip {
    private static final String KEY = "musicapps";

    private final Activity a;
    private final FrameLayout root;
    private AudioManager am;
    private AudioDeviceCallback cb;
    private LinearLayout strip;

    MusicStrip(Activity a, FrameLayout root) {
        this.a = a;
        this.root = root;
    }

    // ----- storage -----
    static Set<String> apps(Context c) {
        SharedPreferences sp = c.getSharedPreferences("tinku", Context.MODE_PRIVATE);
        return new HashSet<String>(sp.getStringSet(KEY, new HashSet<String>()));
    }

    static boolean isMusic(Context c, String pkg) {
        return apps(c).contains(pkg);
    }

    static void setMusic(Context c, String pkg, boolean on) {
        Set<String> s = apps(c);
        if (on) s.add(pkg); else s.remove(pkg);
        c.getSharedPreferences("tinku", Context.MODE_PRIVATE).edit().putStringSet(KEY, s).apply();
    }

    // ----- lifecycle -----
    void start() {
        try {
            am = (AudioManager) a.getSystemService(Context.AUDIO_SERVICE);
            if (cb == null) {
                cb = new AudioDeviceCallback() {
                    @Override
                    public void onAudioDevicesAdded(AudioDeviceInfo[] added) {
                        refresh();
                    }

                    @Override
                    public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) {
                        refresh();
                    }
                };
                am.registerAudioDeviceCallback(cb, null);
            }
        } catch (Exception e) {
            // audio service paina sakiyena
        }
        refresh();
    }

    void stop() {
        try {
            if (am != null && cb != null) am.unregisterAudioDeviceCallback(cb);
        } catch (Exception e) {
            // pahilai hatisakeko
        }
        cb = null;
        if (strip != null) {
            root.removeView(strip);
            strip = null;
        }
    }

    private boolean headphonesConnected() {
        if (am == null) return false;
        AudioDeviceInfo[] devs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
        for (AudioDeviceInfo d : devs) {
            int t = d.getType();
            // 3 wired headset, 4 wired headphones, 7 BT SCO, 8 BT A2DP, 22 USB headset,
            // 23 hearing aid, 26 BLE headset, 27 BLE speaker
            if (t == 3 || t == 4 || t == 7 || t == 8 || t == 22 || t == 23 || t == 26 || t == 27) {
                return true;
            }
        }
        return false;
    }

    private int dp(int v) {
        return (int) (v * a.getResources().getDisplayMetrics().density);
    }

    void refresh() {
        if (strip != null) {
            root.removeView(strip);
            strip = null;
        }
        if (!headphonesConnected()) return;
        Set<String> pkgs = apps(a);
        if (pkgs.isEmpty()) return;

        final PackageManager pm = a.getPackageManager();
        LinearLayout s = new LinearLayout(a);
        s.setOrientation(LinearLayout.HORIZONTAL);
        s.setGravity(Gravity.CENTER_VERTICAL);
        s.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xCC1E1E1E);
        bg.setCornerRadius(dp(30));
        s.setBackground(bg);

        ImageView note = new ImageView(a);
        note.setImageDrawable(new Glyphs(Glyphs.MUSIC, 0xFFFFFFFF));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(dp(24), dp(24));
        nlp.rightMargin = dp(10);
        s.addView(note, nlp);

        int count = 0;
        for (final String pkg : pkgs) {
            final Intent li = pm.getLaunchIntentForPackage(pkg);
            if (li == null) continue;
            ResolveInfo ri = pm.resolveActivity(li, 0);
            ImageView iv = new ImageView(a);
            if (ri != null) {
                iv.setImageDrawable(AppAdapter.iconOf(a, ri, 0xFFFFFFFF));
            } else {
                try {
                    iv.setImageDrawable(pm.getApplicationIcon(pkg));
                } catch (Exception e) {
                    continue;
                }
            }
            iv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    a.startActivity(li);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
            lp.leftMargin = dp(6);
            lp.rightMargin = dp(6);
            s.addView(iv, lp);
            count++;
        }
        if (count == 0) return;

        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        flp.bottomMargin = dp(40);
        root.addView(s, flp);
        strip = s;
    }
}
