package com.tinku.play;

import com.tinku.glasslauncher.R;

import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Tinku Play: video player */
public class PlayerActivity extends Activity {
    private VideoView video;
    private MediaPlayer mp;
    private FrameLayout root;
    private LinearLayout top, mid, bottom;
    private TextView title, speed, elapsed, total, subs;
    private ImageView playBtn;
    private SeekBar seek, vol;
    private AudioManager am;
    private Uri uri;
    private final ArrayList<Uri> list = new ArrayList<Uri>();
    /** "Play Next" queue: current video pachhi yehi order ma bajchha */
    private final ArrayList<Uri> next = new ArrayList<Uri>();
    private final float[] speeds = {1f, 1.25f, 1.5f, 2f, 0.5f};
    private int sp = 0, pos = 0;
    private boolean fill = false, picking, wasPlaying;
    /** subtitle file: {suru ms, ant ms} ra text */
    private final ArrayList<int[]> cueTime = new ArrayList<int[]>();
    private final ArrayList<String> cueText = new ArrayList<String>();
    private final Handler h = new Handler(Looper.getMainLooper());

    private final Runnable tick = new Runnable() {
        public void run() {
            if (mp != null) {
                int p = video.getCurrentPosition();
                seek.setProgress(p);
                elapsed.setText(time(p));
                playIcon(video.isPlaying());
                if (!cueTime.isEmpty()) {
                    String now = "";
                    for (int i = 0; i < cueTime.size(); i++)
                        if (p >= cueTime.get(i)[0] && p <= cueTime.get(i)[1]) { now = cueText.get(i); break; }
                    subs.setText(now);
                }
            }
            if (PlayService.sleepAt > 0 && PlayService.live == null
                    && SystemClock.elapsedRealtime() >= PlayService.sleepAt) {
                PlayService.sleepAt = 0;
                video.pause();
                wasPlaying = false;
            }
            h.postDelayed(this, 250);
        }
    };
    private final Runnable hide = () -> controls(false);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(0xFF000000);
        getWindow().setNavigationBarColor(0xFF000000);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams wp = getWindow().getAttributes();
            wp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(wp);
        }
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        video = new VideoView(this);
        root.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        subs = text("", 18);
        subs.setGravity(Gravity.CENTER);
        subs.setShadowLayer(6, 0, 0, 0xFF000000);
        root.addView(subs, at(Gravity.BOTTOM, 150));

        top = column();
        LinearLayout t = line();
        t.addView(icon("back", 40, v -> finish()));
        title = text("", 16);
        title.setSingleLine(true);
        t.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        speed = btn("1x", v -> { sp = (sp + 1) % speeds.length; applySpeed(); });
        t.addView(speed);
        t.addView(icon("fit", 40, v -> { fill = !fill; fit(); }));
        top.addView(t);
        LinearLayout n = line();
        n.addView(icon("headphones", 40, v -> { if (background()) finish(); }));
        n.addView(icon("folder", 40, v -> pick("video/*", 2)));
        n.addView(icon("sleep", 40, v -> sleepMenu()));
        n.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        n.addView(flat("+ Play Next", v -> playNextMenu()));
        n.addView(flat("‹ Prev", v -> skip(-1)));
        n.addView(flat("Next ›", v -> skip(1)));
        top.addView(n);
        root.addView(top, at(Gravity.TOP, 0));

        mid = line();
        mid.setGravity(Gravity.CENTER);
        mid.addView(icon("replay", 38, v -> video.seekTo(0)));
        mid.addView(icon("back10", 42, v -> video.seekTo(Math.max(0, video.getCurrentPosition() - 10000))));
        playBtn = icon("pause", 58, v -> {
            boolean was = video.isPlaying();
            if (was) video.pause(); else video.start();
            playIcon(!was);
        });
        ((GradientDrawable) playBtn.getBackground()).setColor(0xFFFFFFFF);
        playBtn.setColorFilter(0xFF000000);
        mid.addView(playBtn);
        mid.addView(icon("fwd10", 42, v -> video.seekTo(video.getCurrentPosition() + 10000)));
        mid.addView(icon("stop", 38, v -> { video.pause(); video.seekTo(0); }));
        root.addView(mid, at(Gravity.CENTER, 0));

        bottom = column();
        LinearLayout times = line();
        elapsed = text("0:00", 12);
        total = text("0:00", 12);
        times.addView(elapsed, new LinearLayout.LayoutParams(0, -2, 1));
        times.addView(total);
        bottom.addView(times);
        seek = new SeekBar(this);
        seek.setOnSeekBarChangeListener(onSeek(p -> video.seekTo(p)));
        bottom.addView(seek);
        LinearLayout c = line();
        c.addView(icon("vol", 40, v -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_TOGGLE_MUTE, 0)));
        vol = new SeekBar(this);
        vol.setMax(am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        vol.setProgress(am.getStreamVolume(AudioManager.STREAM_MUSIC));
        vol.setOnSeekBarChangeListener(onSeek(p -> am.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0)));
        c.addView(vol, new LinearLayout.LayoutParams(0, -2, 1));
        c.addView(icon("note", 40, v -> tracks(MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO, "Audio")));
        c.addView(icon("cc", 40, v -> subtitleMenu()));
        c.addView(icon("rotate", 40, v -> setRequestedOrientation(
            getResources().getConfiguration().orientation == 1
                ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT)));
        c.addView(icon("exitfull", 40, v -> controls(false)));
        bottom.addView(c);
        root.addView(bottom, at(Gravity.BOTTOM, 0));

        root.setOnClickListener(v -> controls(top.getVisibility() != View.VISIBLE));
        setContentView(root);

        video.setOnPreparedListener(m -> {
            mp = m;
            seek.setMax(video.getDuration());
            total.setText(time(video.getDuration()));
            fit();
            if (pos > 0) video.seekTo(pos);
            video.start();
            if (sp != 0) applySpeed();
            m.setOnTimedTextListener((x, tt) -> subs.setText(tt == null ? "" : tt.getText()));
            autoSubtitle(-1);
        });
        video.setOnCompletionListener(m -> skip(1));

        String perm = Build.VERSION.SDK_INT >= 33 ? "android.permission.READ_MEDIA_VIDEO"
            : "android.permission.READ_EXTERNAL_STORAGE";
        if (checkSelfPermission(perm) != 0) requestPermissions(new String[]{perm}, 1);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0)
            requestPermissions(new String[]{perm, "android.permission.POST_NOTIFICATIONS"}, 1);
        open(getIntent());
        h.post(tick);
        controls(true);
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); open(i); }

    @SuppressWarnings("deprecation")
    private void open(Intent i) {
        Uri u = i.getData();
        if (u == null) u = (Uri) i.getParcelableExtra(Intent.EXTRA_STREAM);
        if (u == null) u = mediaLink(i.getStringExtra(Intent.EXTRA_TEXT));
        if (u == null) {
            toast("यो link सिधै चल्दैन (YouTube जस्ता page link हुँदैन)");
            if (uri == null) finish();
            return;
        }
        pos = 0;
        play(u);
    }

    /** Share gareko text bhitra sidhai video/audio file ko link */
    private Uri mediaLink(String text) {
        if (text == null) return null;
        for (String w : text.split("\\s+")) {
            if (!w.startsWith("https://")) continue;
            Uri u = Uri.parse(w);
            String p = u.getPath();
            if (p != null && p.toLowerCase(Locale.US).matches(".*\\.(mp4|m3u8|webm|mkv|3gp|mov|m4a|mp3)"))
                return u;
        }
        return null;
    }

    private void play(Uri u) {
        uri = u;
        mp = null;
        subs.setText("");
        cueTime.clear();
        cueText.clear();
        title.setText(name(u));
        video.setVideoURI(u);
    }

    private String name(Uri u) {
        try (Cursor c = getContentResolver().query(u,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception e) { /* file uri */ }
        return String.valueOf(u.getLastPathSegment());
    }

    /** Phone ka sabai video (naya pahile) bata aghillo/pachhillo */
    private void skip(int step) {
        if (step > 0 && !next.isEmpty()) {
            pos = 0;
            Uri q = next.remove(0);
            play(q);
            return;
        }
        if (list.isEmpty()) {
            Uri base = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
            try (Cursor c = getContentResolver().query(base, new String[]{"_id"}, null, null,
                    "date_added DESC")) {
                while (c != null && c.moveToNext()) list.add(ContentUris.withAppendedId(base, c.getLong(0)));
            } catch (Exception e) { /* permission chhaina */ }
        }
        if (list.isEmpty()) return;
        int at = -1;
        String now = name(uri);
        for (int i = 0; i < list.size() && at < 0; i++)
            if (list.get(i).equals(uri) || name(list.get(i)).equals(now)) at = i;
        pos = 0;
        play(list.get((at + step + list.size()) % list.size()));
    }

    private void applySpeed() {
        speed.setText((speeds[sp] + "x").replace(".0x", "x"));
        if (mp != null) try { mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(speeds[sp])); }
        catch (Exception e) { toast("Speed milena"); }
    }

    /** fill = screen bharne (kinara katinchha), natra pura video */
    private void fit() {
        if (mp == null || mp.getVideoWidth() == 0) return;
        float sx = root.getWidth() / (float) mp.getVideoWidth();
        float sy = root.getHeight() / (float) mp.getVideoHeight();
        float k = fill ? Math.max(sx, sy) / Math.min(sx, sy) : 1f;
        video.setScaleX(k);
        video.setScaleY(k);
    }

    private void tracks(int type, String label) {
        if (mp == null) return;
        ArrayList<String> names = new ArrayList<String>();
        ArrayList<Integer> ids = new ArrayList<Integer>();
        try {
            MediaPlayer.TrackInfo[] all = mp.getTrackInfo();
            for (int i = 0; i < all.length; i++) if (all[i].getTrackType() == type) {
                ids.add(i);
                names.add(label + " " + ids.size() + " (" + langName(all[i].getLanguage()) + ")");
            }
        } catch (Exception e) { /* track info chhaina */ }
        if (ids.isEmpty()) { toast(label + " track chhaina"); return; }
        new AlertDialog.Builder(this).setTitle(label)
            .setItems(names.toArray(new String[0]), (d, w) -> {
                try {
                    mp.selectTrack(ids.get(w));
                    if (type == MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO) autoSubtitle(ids.get(w));
                } catch (Exception e) { toast("Milena"); }
            }).show();
    }

    // ===== Play Next =====
    private void playNextMenu() {
        final ArrayList<Uri> vids = new ArrayList<Uri>();
        final ArrayList<String> names = new ArrayList<String>();
        Uri base = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        try (Cursor c = getContentResolver().query(base,
                new String[]{"_id", MediaStore.Video.Media.DISPLAY_NAME}, null, null, "date_added DESC")) {
            while (c != null && c.moveToNext() && vids.size() < 300) {
                vids.add(ContentUris.withAppendedId(base, c.getLong(0)));
                names.add(c.getString(1));
            }
        } catch (Exception e) { /* permission chhaina */ }
        String[] items = new String[names.size() + 1];
        items[0] = "📁 File छान्ने…";
        for (int i = 0; i < names.size(); i++) items[i + 1] = names.get(i);
        String head = "Play Next" + (next.isEmpty() ? "" : " (queue: " + next.size() + ")");
        new AlertDialog.Builder(this).setTitle(head)
            .setItems(items, (d, w) -> {
                if (w == 0) pick("video/*", 4);
                else queueNext(vids.get(w - 1));
            })
            .setNeutralButton(next.isEmpty() ? null : "Queue खाली", (d, w) -> {
                next.clear();
                toast("Queue खाली भयो");
            })
            .setNegativeButton("बन्द", null).show();
    }

    /** Hal ko video pachhi sidhai bajne: pahile thapeko pahile, tyas pachhi naya (queue order) */
    private void queueNext(Uri u) {
        next.add(u);
        toast("अर्को बज्छ: " + name(u) + (next.size() > 1 ? " (#" + next.size() + ")" : ""));
    }

    // ===== Subtitle: audio ko bhasha anusar =====
    /** hin/hi/hindi -> hi, eng/en -> en, nep/npi/ne -> ne */
    private String lang(String l) {
        if (l == null) return "";
        l = l.trim().toLowerCase(Locale.US);
        if (l.startsWith("hin") || l.equals("hi")) return "hi";
        if (l.startsWith("eng") || l.equals("en") || l.startsWith("en-") || l.startsWith("en_")) return "en";
        if (l.startsWith("nep") || l.startsWith("npi") || l.equals("ne")) return "ne";
        return l.length() > 2 ? l.substring(0, 2) : l;
    }

    private String langName(String l) {
        String c = lang(l);
        if (c.isEmpty() || c.equals("un") || c.equals("und")) return "unknown";
        if (c.equals("hi")) return "हिन्दी";
        if (c.equals("en")) return "English";
        if (c.equals("ne")) return "नेपाली";
        return l;
    }

    /** Audio track ko bhasha jun cha, tyahi bhasha ko subtitle track (hindi->hindi, english->english, nepali->nepali) */
    private void autoSubtitle(int audioIdx) {
        if (mp == null || !cueTime.isEmpty()) return;
        try {
            MediaPlayer.TrackInfo[] all = mp.getTrackInfo();
            if (audioIdx < 0) {
                audioIdx = mp.getSelectedTrack(MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO);
                if (audioIdx < 0) {
                    for (int i = 0; i < all.length && audioIdx < 0; i++)
                        if (all[i].getTrackType() == MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO) audioIdx = i;
                }
            }
            if (audioIdx < 0 || audioIdx >= all.length) return;
            String want = lang(all[audioIdx].getLanguage());
            if (want.isEmpty() || want.equals("un")) return;
            for (int i = 0; i < all.length; i++) {
                if (all[i].getTrackType() != MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT
                        && all[i].getTrackType() != MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_SUBTITLE) continue;
                if (lang(all[i].getLanguage()).equals(want)) {
                    mp.selectTrack(i);
                    subs.setVisibility(View.VISIBLE);
                    toast("Subtitle: " + langName(all[i].getLanguage()));
                    return;
                }
            }
        } catch (Exception e) { /* track info chhaina */ }
    }

    private void controls(boolean on) {
        int v = on ? View.VISIBLE : View.GONE;
        top.setVisibility(v);
        mid.setVisibility(v);
        bottom.setVisibility(v);
        getWindow().getDecorView().setSystemUiVisibility(on ? 0
            : View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
              | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        h.removeCallbacks(hide);
        if (on) h.postDelayed(hide, 5000);
    }

    @Override public void onUserInteraction() {
        if (top != null && top.getVisibility() == View.VISIBLE) {
            h.removeCallbacks(hide);
            h.postDelayed(hide, 5000);
        }
    }
    @Override protected void onPause() {
        super.onPause();
        wasPlaying = video.isPlaying();
        pos = video.getCurrentPosition();
        video.pause();
    }

    /** Home thichda wa screen off huda aawaj background ma jaari */
    @Override protected void onStop() {
        super.onStop();
        if (wasPlaying && !picking && !isFinishing()) background();
        mp = null;
    }

    /** Background bata farkida tyahi thau bata video */
    @Override protected void onStart() {
        super.onStart();
        picking = false;
        PlayService b = PlayService.live;
        if (b != null) {
            if (uri != null && uri.equals(PlayService.uri)) {
                pos = b.position();
                if (mp != null) video.seekTo(pos);
            }
            stopService(new Intent(this, PlayService.class));
        }
    }

    private boolean background() {
        if (uri == null) return false;
        Intent i = new Intent(this, PlayService.class).setData(uri)
            .putExtra("name", name(uri)).putExtra("speed", speeds[sp])
            .putExtra("pos", mp != null && video.getCurrentPosition() > 0 ? video.getCurrentPosition() : pos)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        for (int t = 0; t < 2; t++) {
            try {
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
                video.pause();
                wasPlaying = false;
                return true;
            } catch (SecurityException e) {
                i.setFlags(0);
            } catch (Exception e) {
                break;
            }
        }
        toast("Background ma chalena");
        return false;
    }

    private void pick(String type, int code) {
        picking = true;
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType(type), code);
        } catch (Exception e) {
            picking = false;
            toast("File picker chhaina");
        }
    }

    @Override protected void onActivityResult(int code, int result, Intent d) {
        if (result != RESULT_OK || d == null || d.getData() == null) return;
        if (code == 2) { pos = 0; play(d.getData()); }
        else if (code == 4) queueNext(d.getData());
        else loadSubtitle(d.getData());
    }

    private void sleepMenu() {
        final int[] min = {10, 15, 30, 45, 60, 0};
        String title = "Sleep timer";
        if (PlayService.sleepAt > 0)
            title += " (" + ((PlayService.sleepAt - SystemClock.elapsedRealtime()) / 60000 + 1) + " min बाँकी)";
        new AlertDialog.Builder(this).setTitle(title)
            .setItems(new String[]{"10 min", "15 min", "30 min", "45 min", "60 min", "बन्द गर्ने"}, (d, w) -> {
                PlayService.sleepAt = min[w] == 0 ? 0 : SystemClock.elapsedRealtime() + min[w] * 60000L;
                toast(min[w] == 0 ? "Sleep timer बन्द" : min[w] + " min पछि बन्द हुन्छ");
            }).show();
    }

    private void subtitleMenu() {
        new AlertDialog.Builder(this).setTitle("Subtitle")
            .setItems(new String[]{"Subtitle file छान्ने (.srt / .vtt)", "Video भित्रको track", "बन्द गर्ने"},
                (d, w) -> {
                    if (w == 0) pick("*/*", 3);
                    else if (w == 1) tracks(MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT, "Subtitle");
                    else {
                        cueTime.clear();
                        cueText.clear();
                        subs.setText("");
                        subs.setVisibility(View.GONE);
                        return;
                    }
                    subs.setVisibility(View.VISIBLE);
                }).show();
    }

    private void loadSubtitle(Uri u) {
        cueTime.clear();
        cueText.clear();
        java.util.regex.Pattern at = java.util.regex.Pattern.compile(
            "(?:(\\d+):)?(\\d\\d):(\\d\\d)[,.](\\d{3})\\s*-->\\s*(?:(\\d+):)?(\\d\\d):(\\d\\d)[,.](\\d{3})");
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(
                getContentResolver().openInputStream(u), "UTF-8"))) {
            String line;
            int[] time = null;
            StringBuilder text = new StringBuilder();
            do {
                line = r.readLine();
                java.util.regex.Matcher m = line == null ? null : at.matcher(line);
                if (m != null && m.find()) {
                    time = new int[]{ms(m, 1), ms(m, 5)};
                } else if (line == null || line.trim().isEmpty()) {
                    if (time != null && text.length() > 0) {
                        cueTime.add(time);
                        cueText.add(text.toString().trim());
                    }
                    time = null;
                    text.setLength(0);
                } else if (time != null) {
                    text.append(line.replaceAll("<[^>]*>", "")).append('\n');
                }
            } while (line != null);
        } catch (Exception e) {
            // tala ko message le bhanchha
        }
        toast(cueTime.isEmpty() ? "Subtitle padhna sakiyena" : "Subtitle थपियो");
    }

    private int ms(java.util.regex.Matcher m, int g) {
        int hr = m.group(g) == null ? 0 : Integer.parseInt(m.group(g));
        return ((hr * 60 + Integer.parseInt(m.group(g + 1))) * 60 + Integer.parseInt(m.group(g + 2))) * 1000
            + Integer.parseInt(m.group(g + 3));
    }
    @Override protected void onDestroy() { h.removeCallbacksAndMessages(null); super.onDestroy(); }
    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        root.post(() -> fit());
    }

    private interface IntSink { void set(int v); }
    private SeekBar.OnSeekBarChangeListener onSeek(final IntSink s) {
        return new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean user) { if (user) s.set(p); }
            public void onStartTrackingTouch(SeekBar b) { h.removeCallbacks(hide); }
            public void onStopTrackingTouch(SeekBar b) { h.postDelayed(hide, 5000); }
        };
    }
    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private String time(int ms) { return String.format(Locale.US, "%d:%02d", ms / 60000, ms / 1000 % 60); }
    private TextView text(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(0xFFFFFFFF);
        t.setPadding(dp(8), dp(4), dp(8), dp(4));
        return t;
    }
    private TextView flat(String s, View.OnClickListener l) {
        TextView t = text(s, 14);
        t.setOnClickListener(l);
        return t;
    }
    private TextView btn(String s, View.OnClickListener l) {
        TextView t = flat(s, l);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, 0);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xCC2C2C2C);
        t.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(44), dp(44));
        p.setMargins(dp(4), dp(4), dp(4), dp(4));
        t.setLayoutParams(p);
        return t;
    }
    private ImageView icon(String n, int size, View.OnClickListener l) {
        ImageView v = new ImageView(this);
        v.setImageResource(res(n));
        int pad = dp(size) / 4;
        v.setPadding(pad, pad, pad, pad);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xCC2C2C2C);
        v.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(size), dp(size));
        p.setMargins(dp(5), dp(4), dp(5), dp(4));
        v.setLayoutParams(p);
        v.setOnClickListener(l);
        return v;
    }
    private int res(String n) {
        switch (n) {
            case "back": return R.drawable.tp_back;
            case "fit": return R.drawable.tp_fit;
            case "replay": return R.drawable.tp_replay;
            case "back10": return R.drawable.tp_back10;
            case "fwd10": return R.drawable.tp_fwd10;
            case "play": return R.drawable.tp_play;
            case "stop": return R.drawable.tp_stop;
            case "vol": return R.drawable.tp_vol;
            case "note": return R.drawable.tp_note;
            case "cc": return R.drawable.tp_cc;
            case "exitfull": return R.drawable.tp_exitfull;
            case "headphones": return R.drawable.tp_headphones;
            case "folder": return R.drawable.tp_folder;
            case "sleep": return R.drawable.tp_sleep;
            case "rotate": return R.drawable.tp_rotate;
            default: return R.drawable.tp_pause;
        }
    }
    private void playIcon(boolean playing) { playBtn.setImageResource(res(playing ? "pause" : "play")); }
    private LinearLayout line() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(8), dp(8), dp(8), dp(8));
        l.setBackgroundColor(0xFF000000);
        return l;
    }
    private FrameLayout.LayoutParams at(int g, int bottomDp) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, g);
        p.bottomMargin = dp(bottomDp);
        return p;
    }
}
