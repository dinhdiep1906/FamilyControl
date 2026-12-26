package vn.familycontrol.app;

import android.content.*;
import android.os.Build;

/** Restore the previously enabled, visible service after a normal boot or app update. */
public class StartupReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        String act=i.getAction();
        if(!Intent.ACTION_BOOT_COMPLETED.equals(act)&&!Intent.ACTION_MY_PACKAGE_REPLACED.equals(act))return;
        Backend b=new Backend(c);
        if(b.role().isEmpty()||!b.p.getBoolean("monitorEnabled",false))return;
        try{c.startForegroundService(new Intent(c,MonitorService.class));}catch(RuntimeException ignored){
            // Some OEMs, force-stop states and battery policies block boot starts.
            // MainActivity retries when the family opens the app.
        }
    }
}
