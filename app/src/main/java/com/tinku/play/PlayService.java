package com.tinku.play;

import com.tinku.glasslauncher.R;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.net.Uri;
import android.os.*;

/** Video ko aawaj background ma: notification / lock screen control sahit */
public class PlayService extends Service {
    static PlayService live;
    static Uri uri;
    /** Sleep timer: yo samay (elapsedRealtime) ma banda; 0 = off */
    static long sleepAt;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final Runnable sleepCheck = new Runnable() {
        public void run() {
            if (sleepAt > 0 && SystemClock.elapsedRealtime() >= sleepAt) {
                sleepAt = 0;
                stopSelf();
            } else timer.postDelayed(this, 1000);
        }
    };
    private MediaPlayer mp;
    private MediaSession session;
    private AudioManager am;
    private boolean ready;
    private String name = "";
    private int start;

    private final AudioManager.OnAudioFocusChangeListener focus = f -> {
        if (f < 0 && ready && mp.isPlaying()) { mp.pause(); show(); }
    };

    int position() { return ready ? mp.getCurrentPosition() : start; }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        live = this;
        timer.post(sleepCheck);
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        session = new MediaSession(this, "TinkuPlay");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { act("toggle"); }
            @Override public void onPause() { act("toggle"); }
            @Override public void onStop() { act("stop"); }
            @Override public void onSeekTo(long p) { if (ready) { mp.seekTo((int) p); show(); } }
        });
        session.setActive(true);
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager.class)
            .createNotificationChannel(new NotificationChannel("play", "Background play",
                NotificationManager.IMPORTANCE_LOW));
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i == null) { stopSelf(); return START_NOT_STICKY; }
        if (i.getAction() != null) { act(i.getAction()); return START_NOT_STICKY; }
        uri = i.getData();
        name = i.getStringExtra("name");
        start = i.getIntExtra("pos", 0);
        final float speed = i.getFloatExtra("speed", 1f);
        ready = false;
        show();
        if (mp != null) mp.release();
        mp = new MediaPlayer();
        mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        try {
            mp.setDataSource(this, uri);
            mp.setOnPreparedListener(m -> {
                ready = true;
                m.seekTo(start);
                am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
                m.start();
                if (speed != 1f) try { m.setPlaybackParams(m.getPlaybackParams().setSpeed(speed)); }
                catch (Exception e) { /* speed milena */ }
                show();
            });
            mp.setOnCompletionListener(m -> stopSelf());
            mp.prepareAsync();
        } catch (Exception e) {
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void act(String a) {
        if ("stop".equals(a)) { stopSelf(); return; }
        if (!ready) return;
        if ("toggle".equals(a)) { if (mp.isPlaying()) mp.pause(); else mp.start(); }
        if ("back".equals(a)) mp.seekTo(Math.max(0, mp.getCurrentPosition() - 10000));
        if ("fwd".equals(a)) mp.seekTo(mp.getCurrentPosition() + 10000);
        show();
    }

    private Notification.Action button(int icon, String a) {
        PendingIntent p = PendingIntent.getService(this, a.hashCode(),
            new Intent(this, PlayService.class).setAction(a), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(icon, a, p).build();
    }

    private void show() {
        boolean playing = ready && mp.isPlaying();
        session.setMetadata(new MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, name)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "Tinku Play")
            .putLong(MediaMetadata.METADATA_KEY_DURATION, ready ? mp.getDuration() : 0).build());
        session.setPlaybackState(new PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_STOP)
            .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                position(), playing ? 1f : 0f).build());
        Intent open = new Intent(this, PlayerActivity.class).setAction(Intent.ACTION_VIEW)
            .setData(uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, "play") : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.tp_headphones).setContentTitle(name).setContentText("Tinku Play")
            .setContentIntent(PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
            .setOngoing(playing)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(button(R.drawable.tp_back10, "back"))
            .addAction(button(playing ? R.drawable.tp_pause : R.drawable.tp_play, "toggle"))
            .addAction(button(R.drawable.tp_fwd10, "fwd"))
            .addAction(button(R.drawable.tp_stop, "stop"))
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken())
                .setShowActionsInCompactView(0, 1, 2));
        startForeground(7, b.build());
    }

    @Override public void onDestroy() {
        live = null;
        timer.removeCallbacksAndMessages(null);
        ready = false;
        if (mp != null) mp.release();
        am.abandonAudioFocus(focus);
        session.release();
    }
}
