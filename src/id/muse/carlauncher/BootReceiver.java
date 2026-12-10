package id.muse.carlauncher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Setelah head unit menyala ulang, pasang kembali alarm adzan dari
 *  preferensi tersimpan — tanpa menunggu launcher dibuka. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent != null && Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            AdzanArm.schedule(context);
        }
    }
}
