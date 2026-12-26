package vn.familycontrol.app;

import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.app.UiModeManager;
import android.content.res.Configuration;
import android.app.KeyguardManager;

/** Optional, visible administrator permission. Only force-lock is requested. */
public class FamilyDeviceAdmin extends DeviceAdminReceiver {
    static ComponentName component(Context c){return new ComponentName(c,FamilyDeviceAdmin.class);}
    static boolean active(Context c){
        DevicePolicyManager d=c.getSystemService(DevicePolicyManager.class);
        return d!=null&&d.isAdminActive(component(c));
    }
    static boolean supported(Context c){
        UiModeManager u=c.getSystemService(UiModeManager.class);
        return c.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_DEVICE_ADMIN)
            && (u==null||u.getCurrentModeType()!=Configuration.UI_MODE_TYPE_TELEVISION);
    }
    static boolean lockOnce(Context c){
        if(!active(c)||!supported(c))return false;
        KeyguardManager km=c.getSystemService(KeyguardManager.class);
        // Never force a new password or lock an unsecured phone.
        if(km==null||!km.isDeviceSecure())return false;
        try{c.getSystemService(DevicePolicyManager.class).lockNow();return true;}
        catch(RuntimeException e){return false;}
    }
    @Override public CharSequence onDisableRequested(Context c,Intent i){
        return "Tắt quyền này sẽ bỏ tính năng khóa màn hình khi hết giờ. Chỉ bố/mẹ nên thay đổi.";
    }
}
