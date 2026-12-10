package id.muse.carlauncher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Penerima alarm waktu sholat: menyalakan AdzanService. */
public class AdzanReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        Intent s = new Intent(context, AdzanService.class);
        if (intent != null) s.putExtra("prayer", intent.getStringExtra("prayer"));
        try {
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(s);
            else context.startService(s);
        } catch (Exception ignored) {}
        // Rantai memperbarui diri: pasang ulang jendela alarm berikutnya
        // agar adzan tetap terjadwal walau launcher tidak pernah dibuka lagi.
        AdzanArm.schedule(context);
    }
}
