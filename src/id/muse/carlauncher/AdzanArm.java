package id.muse.carlauncher;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.util.Calendar;
import java.util.TimeZone;

/** Memasang alarm adzan 5 waktu dari preferensi tersimpan, tanpa perlu
 *  MainActivity hidup. Dipakai MainActivity, AdzanReceiver (rantai
 *  memperbarui diri setiap adzan berbunyi), dan BootReceiver. */
public final class AdzanArm {
    private static final String[] PRAYER_NAMES = {"Subuh", "Terbit", "Zuhur", "Ashar", "Maghrib", "Isya"};
    private static final int[] ADZAN_IDX = {0, 2, 3, 4, 5};

    private AdzanArm() {}

    public static void schedule(Context ctx) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences("muse-launcher", Context.MODE_PRIVATE);
            boolean on = sp.getBoolean("adzan_on", true);
            double lat, lng;
            if ("manual".equals(sp.getString("prayer_mode", "gps"))) {
                lat = sp.getFloat("prayer_lat", -6.2088f);
                lng = sp.getFloat("prayer_lng", 106.8456f);
            } else {
                lat = sp.getFloat("gps_lat", -6.2088f);
                lng = sp.getFloat("gps_lng", 106.8456f);
            }
            double tz = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3600000.0;
            Calendar c = Calendar.getInstance();
            double[] today = PrayerTimes.compute(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                    c.get(Calendar.DAY_OF_MONTH), lat, lng, tz);
            Calendar t = (Calendar) c.clone();
            t.add(Calendar.DAY_OF_YEAR, 1);
            double[] tomorrow = PrayerTimes.compute(t.get(Calendar.YEAR), t.get(Calendar.MONTH) + 1,
                    t.get(Calendar.DAY_OF_MONTH), lat, lng, tz);
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            long now = System.currentTimeMillis();
            for (int k : ADZAN_IDX) {
                long when = millisOf(today[k], 0);
                if (when <= now) when = millisOf(tomorrow[k], 1);
                Intent i = new Intent(ctx, AdzanReceiver.class);
                i.putExtra("prayer", PRAYER_NAMES[k]);
                PendingIntent pi = PendingIntent.getBroadcast(ctx, 100 + k, i,
                        PendingIntent.FLAG_UPDATE_CURRENT);
                if (on) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
                else am.cancel(pi);
            }
        } catch (Exception ignored) {}
    }

    private static long millisOf(double hours, int addDays) {
        Calendar c = Calendar.getInstance();
        if (addDays != 0) c.add(Calendar.DAY_OF_YEAR, addDays);
        int h = (int) hours;
        int m = (int) Math.round((hours - h) * 60.0);
        if (m == 60) { h += 1; m = 0; }
        c.set(Calendar.HOUR_OF_DAY, h % 24);
        c.set(Calendar.MINUTE, m);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
}
