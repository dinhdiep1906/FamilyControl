package vn.familycontrol.app;
import android.app.Application;

public class FamilyApplication extends Application {
    @Override public void onCreate(){
        super.onCreate();
        PushRegistration.restore(this);
    }
}
