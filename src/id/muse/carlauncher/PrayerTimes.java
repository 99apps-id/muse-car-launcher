package id.muse.carlauncher;

/** Perhitungan jadwal sholat (algoritma PrayTimes) dengan parameter Kemenag RI:
 *  Subuh 20 derajat, Isya 18 derajat, Ashar Syafi'i (faktor bayangan 1),
 *  ihtiyath +2 menit untuk lima waktu sholat. Mengembalikan jam lokal (double)
 *  untuk [Subuh, Terbit, Dzuhur, Ashar, Maghrib, Isya]. */
public final class PrayerTimes {
    private PrayerTimes() {}

    private static double fixAngle(double a) { a = a % 360.0; if (a < 0) a += 360.0; return a; }
    private static double fixHour(double h) { h = h % 24.0; if (h < 0) h += 24.0; return h; }
    private static double dSin(double d) { return Math.sin(Math.toRadians(d)); }
    private static double dCos(double d) { return Math.cos(Math.toRadians(d)); }
    private static double dTan(double d) { return Math.tan(Math.toRadians(d)); }
    private static double dAsin(double x) { return Math.toDegrees(Math.asin(x)); }
    private static double dAcos(double x) { return Math.toDegrees(Math.acos(x)); }
    private static double dAtan2(double y, double x) { return Math.toDegrees(Math.atan2(y, x)); }
    private static double dAcot(double x) { return Math.toDegrees(Math.atan(1.0 / x)); }

    private static double julian(int y, int m, int d) {
        if (m <= 2) { y -= 1; m += 12; }
        double a = Math.floor(y / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + b - 1524.5;
    }

    private static double hourAngle(double angle, double decl, double lat) {
        double num = -dSin(angle) - dSin(decl) * dSin(lat);
        double den = dCos(decl) * dCos(lat);
        double cosH = Math.max(-1.0, Math.min(1.0, num / den));
        return dAcos(cosH) / 15.0;
    }

    public static double[] compute(int year, int month, int day, double lat, double lng, double tzHours) {
        double d = julian(year, month, day) - lng / (15.0 * 24.0);
        double g = fixAngle(357.529 + 0.98560028 * d);
        double q = fixAngle(280.459 + 0.98564736 * d);
        double l = fixAngle(q + 1.915 * dSin(g) + 0.020 * dSin(2 * g));
        double e = 23.439 - 0.00000036 * d;
        double ra = fixHour(dAtan2(dCos(e) * dSin(l), dCos(l)) / 15.0);
        double decl = dAsin(dSin(e) * dSin(l));
        double eqt = q / 15.0 - ra;
        double midDay = fixHour(12.0 - eqt);

        double fajr = midDay - hourAngle(20.0, decl, lat);
        double sunrise = midDay - hourAngle(0.833, decl, lat);
        double dhuhr = midDay;
        double asrAngle = -dAcot(1.0 + dTan(Math.abs(lat - decl)));
        double asr = midDay + hourAngle(asrAngle, decl, lat);
        double maghrib = midDay + hourAngle(0.833, decl, lat);
        double isha = midDay + hourAngle(18.0, decl, lat);

        double adj = tzHours - lng / 15.0;
        double iht = 2.0 / 60.0; // ihtiyath 2 menit
        return new double[] {
            fixHour(fajr + adj) + iht,
            fixHour(sunrise + adj),
            fixHour(dhuhr + adj) + iht,
            fixHour(asr + adj) + iht,
            fixHour(maghrib + adj) + iht,
            fixHour(isha + adj) + iht
        };
    }
}
