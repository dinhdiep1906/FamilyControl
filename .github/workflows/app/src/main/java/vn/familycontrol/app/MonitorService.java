package vn.familycontrol.app;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.*;

/** Explicit foreground monitoring. No screen recordings, app history or personal content. */
public class MonitorService extends Service {
    static volatile MonitorService instance;
    static volatile String snapshot = "{}";
    static volatile String connection = "Đang kết nối...";
    static volatile String childState = "locked";
    static volatile int seconds = 0;
    static volatile boolean requestPending = false;
    static volatile String childName = "Thiết bị của con";
    static volatile long lastSuccessElapsed = 0;
    static final String CHANNEL_ACTIVE="monitor", CHANNEL_ALERT="alerts";
    private final Handler main=new Handler(Looper.getMainLooper());
    private final GrantClock clock=new GrantClock();
    private ScheduledExecutorService network;
    private Backend backend;
    private WindowManager wm;
    private View overlay;
    private TextView overlayTitle,overlayText;
    private Button request15,request30;
    private final Map<String,Boolean> lastOverlay=new HashMap<>(), lastAdmin=new HashMap<>();
    private final Map<String,Boolean> lastNotifications=new HashMap<>();
    private volatile boolean lockedByAdmin=false;
    private volatile String lockAttemptToken="";
    private static volatile long serverBaseline=0, serverBaselineElapsed=0;
    static long serverNow(){
        long base=serverBaseline;
        return base>0?base+Math.max(0,SystemClock.elapsedRealtime()-serverBaselineElapsed):System.currentTimeMillis();
    }
    private final Set<String> warned=new HashSet<>();
    private volatile String grantToken="";
    private volatile long emergencyUntil=0;
    private volatile boolean running=false;
    private volatile boolean requesting=false;
    private String previousState="locked";

    @Override public void onCreate(){
        super.onCreate(); instance=this;
        backend=new Backend(this);wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        notificationChannels();
        Notification n=notification(CHANNEL_ACTIVE,"Family Control đang hoạt động",
            "Theo dõi phiên cấp phép • Không đọc nội dung cá nhân",true);
        if(Build.VERSION.SDK_INT>=34)startForeground(11,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(11,n);
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(backend.role().isEmpty()){stopSelf();return START_NOT_STICKY;}
        if(Backend.ROLE_CHILD.equals(backend.role())&&backend.p.getBoolean("releaseAuthorized",false)){
            releaseChild();return START_NOT_STICKY;
        }
        if(!running){
            running=true; snapshot="{}";connection="Đang kết nối...";lastSuccessElapsed=0;requestPending=false;
            network=Executors.newSingleThreadScheduledExecutor();
            network.scheduleWithFixedDelay(this::poll,0,5,TimeUnit.SECONDS);
            main.post(ticker);
        }
        return START_STICKY;
    }
    private void poll(){
        if(!running)return;
        try{
            if(Backend.ROLE_PARENT.equals(backend.role()))pollParent();else pollChild();
            lastSuccessElapsed=SystemClock.elapsedRealtime();
            connection="Đã đồng bộ";
        }catch(Exception e){
            if(e.getMessage()!=null && (e.getMessage().contains("HTTP 401")||e.getMessage().contains("HTTP 403")) && Backend.ROLE_CHILD.equals(backend.role()))clock.clear();
            connection="Chưa đồng bộ: "+(e.getMessage()==null?"Lỗi kết nối":e.getMessage());
        }
    }
    private void pollParent() throws Exception{
        Backend.Result result=backend.get(backend.devicesPath());
        JSONObject all=result.object();
        serverBaselineElapsed=result.receiptElapsed;serverBaseline=result.serverTime;
        long now=serverNow();
        try{PushRegistration.sync(backend);}catch(Exception e){
            backend.p.edit().putString("pushStatus","Chưa ghi được mã FCM. Kiểm tra Rules 0.2.").apply();
        }
        snapshot=all.toString();
        for(Iterator<String> it=all.keys();it.hasNext();){
            String id=it.next();JSONObject d=all.optJSONObject(id);if(d==null)continue;
            if(d.optBoolean("release"))continue;
            String name=d.optString("name","Thiết bị");
            JSONObject req=d.optJSONObject("request");
            if(req!=null){
                String rid=req.optString("id","");
                if(!rid.isEmpty())
                    AlertCenter.sendOnce(this,Heartbeat.event("request",id,rid),name+" xin thêm thời gian",
                        "Yêu cầu "+req.optInt("minutes",15)+" phút. Mở Family Control để xử lý.");
            }
            JSONObject status=d.optJSONObject("status"),g=d.optJSONObject("grant");
            if(g!=null&&status!=null&&"expired".equals(status.optString("state")) && g.optString("token").equals(status.optString("grantToken"))){
                String token=g.optString("token","");
                if(!token.isEmpty())AlertCenter.sendOnce(this,Heartbeat.event("expired",id,token),
                    name+" đã hết giờ","Thiết bị báo hết thời gian cấp phép.");
            }
            if(status!=null){
                long seen=status.optLong("lastSeen",0);
                if(result.serverTime>0&&Heartbeat.stale(now,seen))AlertCenter.sendOnce(this,Heartbeat.event("offline",id,Long.toString(seen)),
                    name+" chưa kết nối","Chưa nhận trạng thái mới trong 2 phút. Kiểm tra mạng, pin hoặc dịch vụ theo dõi.");
                // Alert on changed permissions, not merely an initial ungranted permission.
                if(!Heartbeat.stale(now,seen)){
                    checkPermission(lastOverlay,id,status,"overlay",name,"quyền hiện lớp chặn",seen);
                    checkPermission(lastAdmin,id,status,"admin",name,"quyền khóa quản trị",seen);
                    checkPermission(lastNotifications,id,status,"notifications",name,"quyền thông báo",seen);
                }
            }
        }
    }
    private void checkPermission(Map<String,Boolean> map,String id,JSONObject s,String field,String name,String title,long seen){
        if(!s.has(field))return;
        boolean active=s.optBoolean(field);
        Boolean old=map.put(id,active);
        if(Boolean.TRUE.equals(old)&&!active)
            AlertCenter.sendOnce(this,Heartbeat.event(field,id,Long.toString(seen)),name+" đã mất "+title,
                "Bố/mẹ kiểm tra lại quyền trên thiết bị này.");
    }
    private JSONObject statusPayload(long now){
        return Backend.json("state",clock.state(now),"remainingSeconds",clock.remaining(now),
            "lastSeen",Backend.stamp(),"overlay",Settings.canDrawOverlays(this),"grantToken",grantToken,
            "admin",FamilyDeviceAdmin.active(this),"notifications",getSystemService(NotificationManager.class).areNotificationsEnabled(),
            "lockedByAdmin",lockedByAdmin);
    }
    private void pollChild() throws Exception{
        // Server-resolved timestamp gives a reliable time reference even if the local clock changes.
        long stampSent=SystemClock.elapsedRealtime();
        JSONObject state=statusPayload(stampSent);
        Backend.Result stamped=backend.put(backend.path()+"/status",state.toString());
        long serverTime=stamped.object().optLong("lastSeen",0);
        Backend.Result received=backend.get(backend.path());
        JSONObject d=received.object();
        if(!backend.uid().equals(d.optString("childUid"))){clock.clear();throw new Exception("Thiết bị đã bị hủy ghép nối.");}
        if(d.optBoolean("release")){
            // Only the parent may set release; acknowledgement is visible before the child disconnects.
            backend.p.edit().putBoolean("releaseAuthorized",true).commit();
            try{if(!d.has("releaseAck"))backend.put(backend.path()+"/releaseAck",Backend.stamp().toString());}
            finally{main.post(this::releaseChild);}
            return;
        }
        JSONObject g=d.optJSONObject("grant");
        if(g==null){clock.clear();throw new Exception("Không có quyền cấp phép.");}
        // Prefer timestamp resolved by the server, projected with monotonic elapsed time.
        long serverNow=serverTime>0?serverTime+Math.max(0,received.receiptElapsed-stamped.receiptElapsed):received.serverTime;
        if(serverNow<=0){clock.clear();throw new Exception("Chưa đọc được thời gian máy chủ.");}
        grantToken=g.optString("token","");
        clock.update(g.optLong("createdAt",0),g.optInt("delayMinutes",-1),g.optInt("minutes",-1),serverNow,received.receiptElapsed);
        childName=d.optString("name","Thiết bị của con");
        requestPending=d.optJSONObject("request")!=null;
        snapshot=d.toString();
        // Report the just-received result, not an old session.
        long now=SystemClock.elapsedRealtime();
        backend.put(backend.path()+"/status",statusPayload(now).toString());
    }
    private void releaseChild(){
        running=false;hideOverlay();clock.clear();
        try{
            android.app.admin.DevicePolicyManager d=getSystemService(android.app.admin.DevicePolicyManager.class);
            if(d!=null&&FamilyDeviceAdmin.active(this))d.removeActiveAdmin(FamilyDeviceAdmin.component(this));
        }catch(RuntimeException ignored){}
        backend.p.edit().clear().apply();
        Toast.makeText(this,"Bố/mẹ đã dừng quản lý thiết bị này.",Toast.LENGTH_LONG).show();
        stopSelf();
    }
    private final Runnable ticker=new Runnable(){
        @Override public void run(){
            if(!running)return;
            if(Backend.ROLE_CHILD.equals(backend.role())){
                long now=SystemClock.elapsedRealtime();
                childState=clock.state(now);seconds=clock.remaining(now);
                boolean locked=!"allowed".equals(childState);
                if(locked&&now>=emergencyUntil)showOverlay();else hideOverlay();
                updateOverlay();
                if(!locked)lockedByAdmin=false;
                // Only one lock attempt after a real allowed session ends; never lock repeatedly.
                if(LockDecision.attempt(previousState,childState,grantToken,lockAttemptToken,now,emergencyUntil)){
                    lockAttemptToken=grantToken;
                    if(FamilyDeviceAdmin.active(MonitorService.this))lockedByAdmin=FamilyDeviceAdmin.lockOnce(MonitorService.this);
                }
                if("expired".equals(childState)&&!"expired".equals(previousState))
                    alert(41,"Đã hết thời gian","Hãy xin bố/mẹ cấp thêm thời gian.");
                if("allowed".equals(childState)){
                    if(seconds<=300 && seconds>60 && warned.add(grantToken+":5"))
                        alert(42,"Sắp hết giờ","Còn không quá 5 phút.");
                    if(seconds<=60 && seconds>0 && warned.add(grantToken+":1"))
                        alert(43,"Sắp hết giờ","Còn không quá 1 phút.");
                }
                previousState=childState;
            }
            main.postDelayed(this,1000);
        }
    };
    void refreshSoon(){if(network!=null&&!network.isShutdown())network.execute(this::poll);}
    void request(int minutes){
        if(requesting||requestPending||network==null||network.isShutdown())return;
        requesting=true; updateOverlay();
        network.execute(()->{
            try{
                // Request is separate from the grant; it can never unlock a device.
                backend.put(backend.path()+"/request",Backend.json("id",Backend.random(),"minutes",minutes,"at",Backend.stamp()).toString());
                requestPending=true;
                main.post(()->Toast.makeText(this,"Đã gửi yêu cầu đến bố/mẹ.",Toast.LENGTH_LONG).show());
                poll();
            }catch(Exception e){
                connection="Không gửi được yêu cầu. Kiểm tra kết nối.";
                main.post(()->Toast.makeText(this,"Chưa gửi được yêu cầu. Hãy thử lại.",Toast.LENGTH_LONG).show());
            }finally{requesting=false;main.post(this::updateOverlay);}
        });
    }
    private boolean tv(){return (getResources().getConfiguration().uiMode&Configuration.UI_MODE_TYPE_MASK)==Configuration.UI_MODE_TYPE_TELEVISION;}
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private void showOverlay(){
        if(overlay!=null||!Settings.canDrawOverlays(this))return;
        try{
            LinearLayout panel=new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);panel.setGravity(Gravity.CENTER);
            panel.setPadding(dp(30),dp(25),dp(30),dp(25));panel.setBackgroundColor(Color.rgb(15,38,51));
            overlayTitle=new TextView(this);overlayTitle.setTextColor(Color.WHITE);overlayTitle.setTextSize(30);
            overlayTitle.setGravity(Gravity.CENTER);overlayTitle.setTypeface(null,android.graphics.Typeface.BOLD);
            panel.addView(overlayTitle,new LinearLayout.LayoutParams(-1,-2));
            overlayText=new TextView(this);overlayText.setTextColor(Color.rgb(203,228,231));overlayText.setTextSize(17);
            overlayText.setGravity(Gravity.CENTER);overlayText.setPadding(0,dp(16),0,dp(24));
            panel.addView(overlayText,new LinearLayout.LayoutParams(-1,-2));
            request15=new Button(this); request15.setText("Xin thêm 15 phút");request15.setOnClickListener(v->request(15));
            request30=new Button(this); request30.setText("Xin thêm 30 phút");request30.setOnClickListener(v->request(30));
            panel.addView(request15,new LinearLayout.LayoutParams(-1,-2));panel.addView(request30,new LinearLayout.LayoutParams(-1,-2));
            if(!tv()){
                Button emergency=new Button(this); emergency.setText("Mở trình gọi điện (khẩn cấp)");
                emergency.setOnClickListener(v->{
                    emergencyUntil=SystemClock.elapsedRealtime()+120000;hideOverlay();
                    try{Intent i=new Intent(Intent.ACTION_DIAL);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);}
                    catch(Exception ignored){Toast.makeText(this,"Hãy sử dụng chức năng gọi khẩn cấp của hệ thống.",Toast.LENGTH_LONG).show();}
                });
                panel.addView(emergency,new LinearLayout.LayoutParams(-1,-2));
            }
            TextView footer=new TextView(this);footer.setTextColor(Color.LTGRAY);footer.setTextSize(13);
            footer.setGravity(Gravity.CENTER);footer.setPadding(0,dp(14),0,0);footer.setText("Family Control · Chỉ bố/mẹ mới có thể cấp phiên mới");
            panel.addView(footer,new LinearLayout.LayoutParams(-1,-2));
            WindowManager.LayoutParams lp=new WindowManager.LayoutParams(-1,-1,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.OPAQUE);
            wm.addView(panel,lp);overlay=panel;request15.requestFocus();updateOverlay();
        }catch(Exception e){overlay=null;}
    }
    private void updateOverlay(){
        if(overlay==null)return;
        overlayTitle.setText("expired".equals(childState)?"Đã hết thời gian":"waiting".equals(childState)?"Chưa đến giờ":"Thiết bị đang hạn chế");
        overlayText.setText(requestPending?"Đã gửi yêu cầu. Chờ bố/mẹ đồng ý.":"Hãy xin thêm thời gian hoặc chờ bố/mẹ cấp phép.\n"+connection);
        request15.setEnabled(!requestPending&&!requesting);request30.setEnabled(!requestPending&&!requesting);
    }
    private void hideOverlay(){
        if(overlay!=null){try{wm.removeView(overlay);}catch(Exception ignored){}overlay=null;}
    }
    private void notificationChannels(){
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL_ACTIVE,"Theo dõi thời gian",NotificationManager.IMPORTANCE_LOW));
        AlertCenter.channels(this);
    }
    private Notification notification(String channel,String title,String message,boolean ongoing){
        Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi=PendingIntent.getActivity(this,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,channel).setSmallIcon(R.drawable.ic_family).setContentTitle(title)
            .setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setContentIntent(pi)
            .setOngoing(ongoing).setAutoCancel(!ongoing).build();
    }
    private void alert(int id,String title,String message){
        try{getSystemService(NotificationManager.class).notify(id,notification(CHANNEL_ALERT,title,message,false));}catch(Exception ignored){}
    }
    @Override public void onDestroy(){
        running=false;main.removeCallbacksAndMessages(null);hideOverlay();
        if(network!=null)network.shutdownNow();instance=null;connection="Đã dừng theo dõi";super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}
