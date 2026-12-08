package dev.nightdim;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 起動時に常駐サービスを立ち上げる。 */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        c.startService(new Intent(c, DimService.class));
    }
}
