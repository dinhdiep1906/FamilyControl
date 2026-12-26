package vn.familycontrol.app;

import android.content.Context;
import android.os.SystemClock;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;

/** Optional push registration. Registers only a parent's installation, never a child's. */
final class PushRegistration {
    static boolean configured(Backend b){return Backend.ROLE_PARENT.equals(b.role())&&b.p.getBoolean("pushEnabled",false);}
    static void configure(Context c,String appId,String project,String sender,String api) throws Exception{
        Backend b=new Backend(c);
        if(!Backend.ROLE_PARENT.equals(b.role()))throw new Exception("Chỉ tài khoản bố/mẹ.");
        appId=appId.trim();project=project.trim();sender=sender.trim();api=api.trim();
        if(!api.matches("[A-Za-z0-9_-]{15,150}")||!sender.matches("[0-9]{5,25}")||!project.matches("[a-z][a-z0-9-]{3,60}")
            ||!appId.matches("1:"+sender+":android:[a-fA-F0-9]+"))
            throw new Exception("Kiểm tra App ID Android, Project ID và Project number trên Firebase.");
        FirebaseOptions o=new FirebaseOptions.Builder()
            .setApplicationId(appId).setApiKey(api)
            .setProjectId(project).setGcmSenderId(sender)
            .setDatabaseUrl(b.p.getString("db","")).build();
        initialize(c,o);
        b.p.edit().putString("pushApp",appId).putString("pushProject",project).putString("pushSender",sender).putString("pushApi",api)
            .putBoolean("pushEnabled",true).putString("pushStatus","Đang lấy mã nhận thông báo…").apply();
        fetch(c);
    }
    private static synchronized void initialize(Context c,FirebaseOptions wanted)throws Exception{
        FirebaseApp app;
        try{app=FirebaseApp.getInstance();}
        catch(IllegalStateException e){app=FirebaseApp.initializeApp(c.getApplicationContext(),wanted);}
        if(!wanted.getApplicationId().equals(app.getOptions().getApplicationId())||
            !wanted.getProjectId().equals(app.getOptions().getProjectId()))
            throw new Exception("Ứng dụng đang dùng Firebase khác. Đóng hẳn app và mở lại trước khi đổi dự án.");
    }
    static void restore(Context c){
        Backend b=new Backend(c);if(!configured(b))return;
        try{
            FirebaseOptions o=new FirebaseOptions.Builder()
                .setApplicationId(b.p.getString("pushApp","")).setApiKey(b.p.getString("pushApi",b.p.getString("api","")))
                .setProjectId(b.p.getString("pushProject","")).setGcmSenderId(b.p.getString("pushSender",""))
                .setDatabaseUrl(b.p.getString("db","")).build();
            initialize(c,o);
            fetch(c);
        }catch(Exception e){b.p.edit().putString("pushStatus","Chưa cấu hình được FCM. Vẫn dùng đồng bộ thường.").apply();}
    }
    private static void fetch(Context c){
        Backend b=new Backend(c);String uid=b.uid();
        try{
            FirebaseMessaging m=FirebaseMessaging.getInstance();m.setAutoInitEnabled(true);
            m.getToken().addOnCompleteListener(t->{
                Backend now=new Backend(c);
                if(!configured(now)||!uid.equals(now.uid()))return;
                if(t.isSuccessful()&&t.getResult()!=null){
                    saveToken(c,t.getResult());
                    if(MonitorService.instance!=null)MonitorService.instance.refreshSoon();
                }else now.p.edit().putString("pushStatus","Chưa lấy được mã FCM. Kiểm tra Google Play services và thông tin dự án.").apply();
            });
        }catch(Exception e){b.p.edit().putString("pushStatus","FCM chưa sẵn sàng. Vẫn dùng đồng bộ thường.").apply();}
    }
    static void saveToken(Context c,String token){
        Backend b=new Backend(c);
        if(!configured(b)||token==null||token.isEmpty()||token.length()>4096)return;
        boolean changed=!token.equals(b.p.getString("pushToken",""));
        android.content.SharedPreferences.Editor ed=b.p.edit().putString("pushToken",token);
        if(changed)ed.remove("pushSentToken").remove("pushSentAt");
        ed.apply();
    }
    static void sync(Backend b)throws Exception{
        if(!configured(b))return;
        String token=b.p.getString("pushToken","");
        if(token.isEmpty())return;
        long now=System.currentTimeMillis(),last=b.p.getLong("pushSentAt",0);
        if(token.equals(b.p.getString("pushSentToken",""))&&now>=last&&now-last<86400000L)return;
        String id=b.p.getString("pushInstall","");
        if(!Backend.segment(id)){id=Backend.random();b.p.edit().putString("pushInstall",id).apply();}
        b.put("families/"+b.uid()+"/pushTokens/"+id,Backend.json("token",token,"updatedAt",Backend.stamp()).toString());
        b.p.edit().putString("pushSentToken",token).putLong("pushSentAt",now)
            .putString("pushStatus","Đã đăng ký FCM · Cần triển khai Cloud Functions để nhận tự động.").apply();
    }
    // Always turn off local receiving even when the internet is unavailable.
    static void disableLocal(Context c){
        Backend b=new Backend(c);
        b.p.edit().putBoolean("pushEnabled",false).remove("pushToken").remove("pushSentToken")
            .remove("pushSentAt").putString("pushStatus","Đã tắt FCM").apply();
        try{FirebaseMessaging m=FirebaseMessaging.getInstance();m.setAutoInitEnabled(false);m.deleteToken();}catch(Exception ignored){}
    }
    static void unregister(Backend b)throws Exception{
        String id=b.p.getString("pushInstall","");
        if(Backend.segment(id)&&Backend.ROLE_PARENT.equals(b.role()))b.delete("families/"+b.uid()+"/pushTokens/"+id);
    }
}
