package id.muse.carlauncher;

import android.service.notification.NotificationListenerService;

/**
 * Layanan pendengar notifikasi (tubuh kosong) — keberadaannya memberi
 * launcher akses ke sesi media aktif (MediaSession) sehingga widget
 * dapat mengendalikan YouTube Music: putar/jeda/lagu berikut/sebelumnya
 * beserta judul & artis. Izin diberikan lewat pengaturan / ADB.
 */
public class MusicListenerService extends NotificationListenerService {
}
