package id.muse.carlauncher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/** Memainkan suara adzan (res/raw/adzan.ogg, CC0 dari Wikimedia Commons)
 *  sebagai layanan latar depan singkat, lalu berhenti sendiri. */
public class AdzanService extends Service {
    private MediaPlayer mp;
    private PowerManager.WakeLock wl;
    private static long lastPlayStart = 0;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        long now = System.currentTimeMillis();
        if (mp != null || now - lastPlayStart < 120000) { stopSelf(); return START_NOT_STICKY; }
        lastPlayStart = now;
        String prayer = intent != null ? intent.getStringExtra("prayer") : "";
        if (prayer == null) prayer = "";

        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            NotificationChannel ch = new NotificationChannel("adzan", "Adzan", NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(ch);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, "adzan")
                : new Notification.Builder(this);
        Notification n = b.setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("Adzan " + prayer)
                .setContentText("Sudah masuk waktu sholat " + prayer)
                .build();
        try { startForeground(7, n); } catch (Exception ignored) {}

        wl = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "muse:adzan");
        try { wl.acquire(5 * 60 * 1000); } catch (Exception ignored) {}

        mp = MediaPlayer.create(this, "Subuh".equals(prayer) ? R.raw.adzan_subuh : R.raw.adzan);
        if (mp == null) { stopSelf(); return START_NOT_STICKY; }
        mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
        mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override public void onCompletion(MediaPlayer m) { stopSelf(); }
        });
        mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer m, int what, int extra) { stopSelf(); return true; }
        });
        try { mp.start(); } catch (Exception e) { stopSelf(); }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        if (mp != null) {
            try { if (mp.isPlaying()) mp.stop(); } catch (Exception ignored) {}
            mp.release(); mp = null;
        }
        if (wl != null && wl.isHeld()) wl.release();
    }
}
