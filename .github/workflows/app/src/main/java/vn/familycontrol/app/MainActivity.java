package vn.familycontrol.app;

import android.Manifest;
import android.app.*;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final int BG=0xFFF1F5F7, NAVY=0xFF123448, TEAL=0xFF147D71, MUTED=0xFF5A7181, RED=0xFFB23B40;
    private Backend backend;
    private LinearLayout root, deviceList;
    private TextView connection, childTimer, childNote, permissionState, pushState;
    private String displayedRole="";
    private Button startChild, request15, request30;
    private EditText duration, delay;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService work=Executors.newSingleThreadExecutor();
    private String rendered="";
    private boolean busy=false, gateUnlocked=false, gateShown=false, gatePrompt=false;
    private static final int PARENT_AUTH=92;
    private int scrollY=0;
    private ScrollView scroll;
    private final Runnable tick=new Runnable(){public void run(){update();main.postDelayed(this,1000);}};

    @Override public void onCreate(Bundle b){
        super.onCreate(b);backend=new Backend(this);
        showScreen();
    }
    @Override protected void onResume(){
        super.onResume();
        if(parentGateEnabled()&&!gateUnlocked&&!gateShown)showScreen();
        main.removeCallbacks(tick);main.post(tick);
        if(!backend.role().isEmpty()&&backend.p.getBoolean("monitorEnabled",false)&&MonitorService.instance==null)beginMonitor(false);
    }
    @Override protected void onPause(){main.removeCallbacks(tick);super.onPause();}
    @Override protected void onStop(){
        super.onStop();
        if(parentGateEnabled()&&!gatePrompt)gateUnlocked=false;
    }
    private boolean parentGateEnabled(){return Backend.ROLE_PARENT.equals(backend.role())&&backend.p.getBoolean("parentGate",false);}
    private void confirmParent(){
        KeyguardManager km=getSystemService(KeyguardManager.class);
        if(km==null||!km.isDeviceSecure()){
            // Android credential was removed. Require a new authenticated parent login instead.
            new AlertDialog.Builder(this).setTitle("Khóa thiết bị không còn thiết lập")
                .setMessage("Để bảo vệ bảng điều khiển, hãy đăng xuất và đăng nhập lại bằng mật khẩu Firebase của bố/mẹ.")
                .setNegativeButton("Hủy",null).setPositiveButton("Đăng nhập lại",(d,w)->{
                    stopService(new Intent(this,MonitorService.class));PushRegistration.disableLocal(this);
                    backend.p.edit().clear().apply();showScreen();
                }).show();return;
        }
        try{
            Intent i=km.createConfirmDeviceCredentialIntent("Family Control","Xác thực bố/mẹ để mở bảng điều khiển.");
            if(i==null){toast("Không mở được xác thực của Android.");return;}
            gatePrompt=true;startActivityForResult(i,PARENT_AUTH);
        }catch(RuntimeException e){gatePrompt=false;toast("Không mở được xác thực của Android.");}
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==PARENT_AUTH){
            gatePrompt=false;
            gateUnlocked=resultCode==RESULT_OK;
            showScreen();
        }
    }
    @Override protected void onDestroy(){main.removeCallbacksAndMessages(null);work.shutdownNow();super.onDestroy();}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable rounded(int c,float radius){
        GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(radius));return d;
    }
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private TextView label(String text,float size,int color,boolean strong){
        TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);
        if(strong)t.setTypeface(null,Typeface.BOLD);return t;
    }
    private void add(LinearLayout p,View v,int top){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(top);p.addView(v,lp);
    }
    private LinearLayout card(LinearLayout p){
        LinearLayout c=vertical();c.setBackground(rounded(Color.WHITE,17));c.setPadding(dp(16),dp(14),dp(16),dp(16));add(p,c,12);return c;
    }
    private Button button(String text,boolean primary,View.OnClickListener on){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(16);b.setMinHeight(dp(46));
        b.setTextColor(primary?Color.WHITE:NAVY);
        b.setBackground(rounded(primary?TEAL:0xFFE1ECEC,12));b.setPadding(dp(10),dp(8),dp(10),dp(8));b.setOnClickListener(on);
        b.setFocusable(true);b.setOnFocusChangeListener((v,focused)->{
            b.setAlpha(focused?0.74f:1f);
            b.setElevation(focused?dp(4):0);
        });
        return b;
    }
    private EditText field(String hint,String value,int type){
        EditText e=new EditText(this);e.setInputType(type);e.setSingleLine(true);e.setTextColor(NAVY);e.setTextSize(16);
        e.setHint(hint);e.setText(value);e.setPadding(dp(8),dp(12),dp(8),dp(12));return e;
    }
    private void heading(String subtitle){
        add(root,label("Family Control",30,NAVY,true),4);
        add(root,label(subtitle,15,MUTED,false),3);
    }
    private void showScreen(){
        displayedRole=backend.role();
        gateShown=false;
        connection=null;deviceList=null;childTimer=null;childNote=null;permissionState=null;pushState=null;rendered="";
        getWindow().setStatusBarColor(BG);
        root=vertical();root.setPadding(dp(18),dp(14),dp(18),dp(26));root.setBackgroundColor(BG);
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);scroll.addView(root);
        // Target 35 edge-to-edge: keep accessible content out of navigation and status bars.
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets x=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(x.left,x.top,x.right,x.bottom);
            }
            return insets;
        });
        setContentView(scroll);scroll.requestApplyInsets();
        if(parentGateEnabled()&&!gateUnlocked){
            gateShown=true;heading("Bảng điều khiển được bảo vệ");
            LinearLayout gate=card(root);add(gate,label("Xác thực bố/mẹ",21,NAVY,true),0);
            add(gate,label("Dùng mã PIN, hình vẽ hoặc mật khẩu khóa màn hình của thiết bị này.",15,MUTED,false),6);
            add(gate,button("Mở bảng điều khiển",true,v->confirmParent()),14);
        }else if(Backend.ROLE_PARENT.equals(backend.role()))parentScreen();
        else if(Backend.ROLE_CHILD.equals(backend.role()))childScreen();
        else setupScreen();
    }
    private void setupScreen(){
        heading("Quản lý thời gian thiết bị trong gia đình");
        LinearLayout config=card(root);add(config,label("1. Kết nối Firebase",20,NAVY,true),0);
        add(config,label("Nhập thông tin dự án của gia đình (cùng một cấu hình trên mọi thiết bị).",14,MUTED,false),5);
        EditText api=field("Web API Key",backend.p.getString("api",getString(R.string.firebase_api_key)),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        EditText db=field("https://...firebasedatabase.app",backend.p.getString("db",getString(R.string.firebase_database_url)),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        add(config,api,7);add(config,db,4);
        LinearLayout parent=card(root);add(parent,label("2A. Máy bố/mẹ",20,NAVY,true),0);
        EditText email=field("Email bố/mẹ đã tạo trên Firebase", "",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText password=field("Mật khẩu bố/mẹ","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        add(parent,email,6);add(parent,password,4);
        add(parent,button("Đăng nhập bố/mẹ",true,v->{
            String k=api.getText().toString(), u=db.getText().toString(), e=email.getText().toString(),p=password.getText().toString();
            run("Đang đăng nhập...",()->{backend.configure(k,u);backend.loginParent(e,p);},()->{
                password.setText("");showScreen();beginMonitor(true);
            });
        }),14);
        LinearLayout child=card(root);add(child,label("2B. Điện thoại / Android TV của con",20,NAVY,true),0);
        add(child,label("Chỉ nhập mã ghép nối do bố/mẹ tạo; không dùng tài khoản bố/mẹ.",14,MUTED,false),6);
        EditText code=field("FC1.mã-gia-đình.mã-thiết-bị","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        add(child,code,6);
        add(child,button("Ghép nối thiết bị",true,v->{
            String k=api.getText().toString(),u=db.getText().toString(),c=code.getText().toString();
            new AlertDialog.Builder(this).setTitle("Xác nhận quản lý thiết bị")
              .setMessage("Ứng dụng sẽ theo dõi phiên thời gian, gửi trạng thái và có thể hiện lớp chặn khi hết giờ. Chỉ cài trên thiết bị của gia đình có sự đồng ý phù hợp.")
              .setNegativeButton("Hủy",null).setPositiveButton("Ghép nối",(d,w)->run("Đang ghép nối...",()->{
                  backend.configure(k,u);backend.pairChild(c);
              },()->showScreen())).show();
        }),12);
        add(root,label("Bản thử nghiệm 0.2 · Không thu thập tin nhắn, màn hình hoặc lịch sử duyệt web.",13,MUTED,false),18);
    }
    private void parentScreen(){
        heading("Bảng điều khiển bố/mẹ");
        connection=label("",14,MUTED,false);add(root,connection,8);
        LinearLayout settings=card(root);add(settings,label("Cấp thời gian sử dụng",20,NAVY,true),0);
        add(settings,label("Thời lượng (phút)",14,MUTED,false),10);
        duration=field("Số phút","30",InputType.TYPE_CLASS_NUMBER);add(settings,duration,0);
        LinearLayout presets=new LinearLayout(this);presets.setOrientation(LinearLayout.HORIZONTAL);
        for(int n:new int[]{15,30,45,60}){
            Button b=button(n+"'",false,v->duration.setText(""+n));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(2),0,dp(2),0);presets.addView(b,p);
        }
        add(settings,presets,4);
        add(settings,label("Bắt đầu sau (phút). Nhập 0 để cấp ngay.",14,MUTED,false),12);
        delay=field("0","0",InputType.TYPE_CLASS_NUMBER);add(settings,delay,0);
        add(settings,label("Phiên tính theo thời gian thực, kể cả khi tắt màn hình.",13,MUTED,false),7);
        add(root,button("+ Thêm thiết bị",true,v->newDeviceDialog()),14);
        deviceList=vertical();add(root,deviceList,0);
        add(root,button(parentGateEnabled()?"Tắt xác thực trước khi mở bảng điều khiển":"Bật bảo vệ bảng điều khiển",false,v->{
            if(parentGateEnabled()){
                new AlertDialog.Builder(this).setTitle("Tắt bảo vệ bảng điều khiển?")
                    .setNegativeButton("Hủy",null).setPositiveButton("Tắt",(d,w)->{backend.p.edit().putBoolean("parentGate",false).apply();showScreen();}).show();
            }else{
                KeyguardManager km=getSystemService(KeyguardManager.class);
                if(km==null||!km.isDeviceSecure()){toast("Hãy thiết lập PIN / mật khẩu khóa màn hình Android trước.");return;}
                backend.p.edit().putBoolean("parentGate",true).apply();gateUnlocked=false;showScreen();
            }
        }),14);
        add(root,button("Thử đồng bộ lại",false,v->{beginMonitor(true);if(MonitorService.instance!=null)MonitorService.instance.refreshSoon();}),14);
        LinearLayout push=card(root);add(push,label("Thông báo đẩy (FCM)",20,NAVY,true),0);
        pushState=label("",14,MUTED,false);add(push,pushState,8);
        add(push,button("Cấu hình nhận thông báo đẩy",false,v->pushDialog()),10);
        add(push,button("Tắt thông báo đẩy",false,v->{
            PushRegistration.disableLocal(this);
            run("Đang hủy đăng ký FCM...",()->PushRegistration.unregister(backend),()->toast("Đã tắt FCM; giữ thông báo đồng bộ thường."));
        }),8);
        add(root,button("Đăng xuất bố/mẹ",false,v->new AlertDialog.Builder(this).setTitle("Đăng xuất?")
            .setMessage("Không nhận được thông báo mới cho đến khi đăng nhập lại. Thiết bị vẫn dùng giới hạn đã cấp.")
            .setNegativeButton("Hủy",null).setPositiveButton("Đăng xuất",(d,w)->{
                stopService(new Intent(this,MonitorService.class));
                PushRegistration.disableLocal(this);
                run("Đang đăng xuất...",()->{
                    try{PushRegistration.unregister(backend);}catch(Exception ignored){}
                    backend.p.edit().clear().apply();
                },this::showScreen);
            }).show()),10);
        update();
    }
    private void pushDialog(){
        LinearLayout f=vertical();f.setPadding(dp(20),0,dp(20),0);
        add(f,label("Tùy chọn: đăng ký Android app vn.familycontrol.app trong cùng dự án Firebase. Cần Cloud Functions đã triển khai.",14,MUTED,false),6);
        EditText app=field("Android App ID: 1:…:android:…",backend.p.getString("pushApp",""),InputType.TYPE_CLASS_TEXT);
        EditText project=field("Project ID",backend.p.getString("pushProject",""),InputType.TYPE_CLASS_TEXT);
        EditText sender=field("Project number / Sender ID",backend.p.getString("pushSender",""),InputType.TYPE_CLASS_NUMBER);
        EditText androidApi=field("Android API key (trong google-services.json)",backend.p.getString("pushApi",backend.p.getString("api","")),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        add(f,app,8);add(f,project,8);add(f,sender,8);add(f,androidApi,8);
        new AlertDialog.Builder(this).setTitle("Kết nối Firebase Cloud Messaging").setView(f)
            .setNegativeButton("Hủy",null).setPositiveButton("Đăng ký",(d,w)->{
                try{
                    PushRegistration.configure(this,app.getText().toString(),project.getText().toString(),sender.getText().toString(),androidApi.getText().toString());
                    askNotifications();beginMonitor(false);
                    toast("Đang đăng ký FCM. Cần triển khai máy chủ thông báo riêng.");
                }catch(Exception e){toast(e.getMessage()==null?"Không cấu hình được FCM.":e.getMessage());}
            }).show();
    }
    private void newDeviceDialog(){
        EditText name=field("Ví dụ: Điện thoại của con","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        new AlertDialog.Builder(this).setTitle("Thêm thiết bị mới").setView(name).setNegativeButton("Hủy",null)
            .setPositiveButton("Tạo mã",(d,w)->{
                String n=name.getText().toString().trim();
                if(n.isEmpty()||n.length()>80){toast("Tên thiết bị phải có từ 1 đến 80 ký tự.");return;}
                String id=Backend.random();
                run("Đang tạo thiết bị...",()->backend.put(backend.devicesPath()+"/"+id,
                    Backend.json("name",n,"grant",Backend.grant(0,0)).toString()),()->{
                        showCode(id);refresh();});
            }).show();
    }
    private void showCode(String id){
        String code="FC1."+backend.uid()+"."+id;
        TextView t=label(code,16,NAVY,false);t.setTextIsSelectable(true);t.setPadding(dp(20),dp(12),dp(20),dp(12));
        new AlertDialog.Builder(this).setTitle("Mã ghép nối một lần").setMessage("Chỉ chia sẻ mã với thiết bị của con. Sau lần ghép nối đầu tiên, mã không dùng lại được.")
            .setView(t).setPositiveButton("Sao chép",(d,w)->{
                getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Family Control",code));toast("Đã sao chép mã.");
            }).setNegativeButton("Đóng",null).show();
    }
    private void refresh(){rendered="";if(MonitorService.instance!=null)MonitorService.instance.refreshSoon();}
    private int number(EditText e,int min,int max){
        try{int n=Integer.parseInt(e.getText().toString());if(n>=min&&n<=max)return n;}catch(Exception ignored){}
        toast("Cần nhập số từ "+min+" đến "+max+".");return -1;
    }
    private void grant(String id,int mins,int wait,boolean clearRequest){
        String path=backend.devicesPath()+"/"+id;
        run("Đang gửi lệnh...",()->{
            backend.put(path+"/grant",Backend.grant(mins,wait).toString());
            if(clearRequest)backend.delete(path+"/request");
        },()->{refresh();toast(mins==0?"Đã gửi lệnh hạn chế.": "Đã cấp "+mins+" phút.");});
    }
    private String stateName(String s){
        if("allowed".equals(s))return "Được sử dụng";
        if("expired".equals(s))return "Đã hết giờ";
        if("waiting".equals(s))return "Chưa đến giờ";
        return "Đang hạn chế";
    }
    private String formatTime(int s){return String.format(Locale.US,"%02d:%02d:%02d",s/3600,(s%3600)/60,s%60);}
    private void renderDevices(String data){
        String key=data+"|"+SystemClock.elapsedRealtime()/15000;
        if(deviceList==null||key.equals(rendered))return;
        rendered=key;deviceList.removeAllViews();
        try{
            JSONObject all=new JSONObject(data);
            if(all.length()==0){
                LinearLayout empty=card(deviceList);add(empty,label("Chưa có thiết bị",18,NAVY,true),0);
                add(empty,label("Chọn Thêm thiết bị để tạo mã ghép nối riêng cho điện thoại hoặc TV của con.",14,MUTED,false),6);return;
            }
            List<String> ids=new ArrayList<>();all.keys().forEachRemaining(ids::add);Collections.sort(ids);
            for(String id:ids){
                JSONObject d=all.optJSONObject(id);if(d==null)continue;
                LinearLayout c=card(deviceList);
                boolean paired=!d.optString("childUid","").isEmpty();
                JSONObject status=d.optJSONObject("status"),g=d.optJSONObject("grant"),req=d.optJSONObject("request");
                add(c,label(d.optString("name","Thiết bị"),21,NAVY,true),0);
                String state=status==null?"locked":status.optString("state","locked");
                long age=status==null?Long.MAX_VALUE:MonitorService.serverNow()-status.optLong("lastSeen",0);
                boolean stale=status==null||age>45000||age< -45000;
                boolean synced=status!=null&&g!=null&&g.optString("token").equals(status.optString("grantToken"));
                boolean released=d.has("releaseAck"),releasing=d.optBoolean("release");
                String msg=released?"Đã dừng quản lý":releasing?"Đang chờ thiết bị xác nhận dừng":!paired?"Chưa ghép nối":stale?"Chưa có phản hồi mới từ thiết bị":!synced?"Đang chờ thiết bị nhận lệnh":stateName(state);
                add(c,label(msg,15,paired&&!stale&&synced&&"allowed".equals(state)?TEAL:MUTED,true),5);
                if(paired&&!releasing&&!stale&&synced&&"allowed".equals(state))add(c,label(formatTime(status.optInt("remainingSeconds")),28,TEAL,true),6);
                if(paired&&status!=null&&!status.optBoolean("overlay"))add(c,label("Thiết bị chưa cấp quyền hiện lớp chặn.",13,RED,false),6);
                if(paired&&status!=null&&status.has("admin"))add(c,label(status.optBoolean("admin")?"Khóa quản trị: đã cấp":"Khóa quản trị: chưa cấp / TV không hỗ trợ",13,MUTED,false),5);
                if(paired&&status!=null&&status.has("notifications")&&!status.optBoolean("notifications"))add(c,label("Quyền thông báo của máy con chưa bật.",13,RED,false),5);
                if(paired&&!releasing&&status!=null&&Heartbeat.stale(MonitorService.serverNow(),status.optLong("lastSeen",0)))add(c,label("Mất phản hồi trên 2 phút. Kiểm tra mạng hoặc dịch vụ theo dõi.",13,RED,false),5);
                if(g!=null&&g.optInt("minutes")>0)add(c,label("Phiên được cấp: "+g.optInt("minutes")+" phút; bắt đầu sau "+g.optInt("delayMinutes")+" phút kể từ lúc cấp.",13,MUTED,false),6);
                if(!paired&&!releasing)add(c,button("Xem mã ghép nối",false,v->showCode(id)),10);
                if(paired&&!releasing){
                    add(c,button("Cấp thời gian đã chọn",true,v->{
                        int m=number(duration,1,1440),w=number(delay,0,1440);if(m>0&&w>=0)grant(id,m,w,true);
                    }),12);
                    add(c,button("Hạn chế ngay",false,v->grant(id,0,0,true)),8);
                }
                if(req!=null&&!releasing){
                    int m=req.optInt("minutes",15);add(c,label("Xin thêm "+m+" phút",17,RED,true),12);
                    add(c,button("Đồng ý "+m+" phút",true,v->grant(id,m,0,true)),6);
                    add(c,button("Từ chối yêu cầu",false,v->run("Đang từ chối...",()->
                        backend.delete(backend.devicesPath()+"/"+id+"/request"),()->{refresh();toast("Đã từ chối. Không cấp thêm.");})),8);
                }
                if(!paired||released){
                    add(c,button("Xóa thiết bị khỏi danh sách",false,v->new AlertDialog.Builder(this).setTitle("Xóa thiết bị?")
                        .setNegativeButton("Hủy",null).setPositiveButton("Xóa",(a,b)->run("Đang xóa...",()->backend.delete(backend.devicesPath()+"/"+id),this::refresh)).show()),10);
                }else if(!releasing){
                    add(c,button("Dừng quản lý thiết bị",false,v->new AlertDialog.Builder(this).setTitle("Dừng quản lý?")
                        .setMessage("Máy con sẽ gỡ lớp chặn, bỏ quyền khóa quản trị của Family Control và dừng theo dõi sau khi nhận được lệnh. Cần có Internet và máy con đang chạy bản 0.2.")
                        .setNegativeButton("Hủy",null).setPositiveButton("Dừng",(a,b)->run("Đang gửi lệnh dừng...",()->backend.put(backend.devicesPath()+"/"+id+"/release","true"),this::refresh)).show()),10);
                }else{
                    add(c,button("Xóa sau khi đã kiểm tra trực tiếp",false,v->new AlertDialog.Builder(this).setTitle("Thiết bị chưa xác nhận dừng")
                        .setMessage("Chỉ xóa nếu bạn đã kiểm tra trực tiếp rằng Family Control trên máy con đã dừng và quyền quản trị đã được bỏ. Nếu chưa, giữ lệnh dừng để máy nhận khi có mạng.")
                        .setNegativeButton("Hủy",null).setPositiveButton("Đã kiểm tra, xóa",(a,b)->run("Đang xóa...",()->backend.delete(backend.devicesPath()+"/"+id),this::refresh)).show()),10);
                }
            }
        }catch(Exception e){add(deviceList,label("Không đọc được danh sách.",14,RED,false),12);}
    }
    private void childScreen(){
        heading("Thiết bị của con");
        connection=label("",14,MUTED,false);add(root,connection,8);
        LinearLayout time=card(root);add(time,label("Thời gian còn lại",18,NAVY,true),0);
        childTimer=label("00:00:00",40,TEAL,true);add(time,childTimer,8);
        childNote=label("Chưa có phiên sử dụng.",16,MUTED,false);add(time,childNote,6);
        request15=button("Xin thêm 15 phút",true,v->request(15));add(time,request15,16);
        request30=button("Xin thêm 30 phút",false,v->request(30));add(time,request30,8);
        LinearLayout config=card(root);add(config,label("Thiết lập trên thiết bị này",20,NAVY,true),0);
        permissionState=label("",14,MUTED,false);add(config,permissionState,8);
        add(config,button("Cấp quyền hiện trên ứng dụng khác",false,v->{
            try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
            catch(Exception ex){try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));}catch(Exception e){toast("Thiết bị không có màn hình cấp quyền này.");}}
        }),10);
        add(config,button("Cấp quyền thông báo",false,v->askNotifications()),8);
        if(FamilyDeviceAdmin.supported(this))add(config,button("Bật khóa màn hình khi hết giờ (tùy chọn)",false,v->{
            if(FamilyDeviceAdmin.active(this)){toast("Đã bật quyền quản trị. Có thể tắt trong Cài đặt Android.");return;}
            new AlertDialog.Builder(this).setTitle("Quyền khóa màn hình")
                .setMessage("Bố/mẹ tự xác nhận quyền quản trị Android. Chỉ khóa màn hình một lần lúc hết phiên hoặc nhận lệnh hạn chế; không đổi mật khẩu, không xóa dữ liệu. Người biết PIN máy vẫn có thể mở khóa. Hạn chế gỡ ứng dụng cho đến khi bỏ quyền quản trị trong Cài đặt.")
                .setNegativeButton("Hủy",null).setPositiveButton("Tiếp tục",(d,w)->{
                    try{startActivity(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,FamilyDeviceAdmin.component(this))
                        .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,"Family Control dùng quyền này để khóa màn hình khi phiên hết hạn."));}
                    catch(RuntimeException ex){toast("Thiết bị không hỗ trợ quyền này.");}
                }).show();
        }),8);
        add(config,label("Nếu cần bảo trì, bố/mẹ cấp một phiên và dùng Cài đặt Android. Tự khôi phục theo dõi sau khi khởi động lại nếu hệ thống cho phép.",13,MUTED,false),8);
        startChild=button("Bắt đầu theo dõi",true,v->beginMonitor(true));add(config,startChild,12);
        add(config,label("Bố/mẹ nên cấp quyền và bật theo dõi trước khi giao máy. Android TV không có quyền lớp chặn sẽ chỉ nhận cảnh báo.",13,MUTED,false),8);
        update();
    }
    private void request(int min){
        if(MonitorService.instance==null){toast("Hãy bật theo dõi trước.");return;}
        MonitorService.instance.request(min);
    }
    private void askNotifications(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},10);
        else toast("Quyền thông báo đã được cấp hoặc không cần hỏi thêm.");
    }
    private void beginMonitor(boolean interactive){
        if(interactive)askNotifications();
        try{
            backend.p.edit().putBoolean("monitorEnabled",true).apply();
            startForegroundService(new Intent(this,MonitorService.class));
            if(interactive)toast("Đã yêu cầu bật theo dõi.");
        }catch(Exception e){backend.p.edit().putBoolean("monitorEnabled",false).apply();toast("Không thể bắt đầu theo dõi. Hãy mở lại ứng dụng.");}
    }
    private void update(){
        if(!displayedRole.equals(backend.role())||(parentGateEnabled()&&!gateUnlocked&&!gateShown)){showScreen();return;}
        if(connection==null)return;
        MonitorService s=MonitorService.instance;
        connection.setText(s==null?"Theo dõi chưa hoạt động":MonitorService.connection);
        if(deviceList!=null){
            // Only redraw on changed data; defer while a TV remote selection is active.
            renderDevices(MonitorService.snapshot);
            if(pushState!=null)pushState.setText(PushRegistration.configured(backend)?backend.p.getString("pushStatus","Đang cấu hình FCM…"):"Chưa bật · Vẫn nhận cảnh báo nếu dịch vụ đồng bộ chạy.");
        }else if(childTimer!=null){
            boolean active=s!=null;
            childTimer.setText(formatTime(active?MonitorService.seconds:0));
            childNote.setText(active?(stateName(MonitorService.childState)+(MonitorService.requestPending?" · Đang chờ bố/mẹ":"")):"Nhấn Bắt đầu theo dõi.");
            request15.setEnabled(active&&!MonitorService.requestPending);request30.setEnabled(active&&!MonitorService.requestPending);
            permissionState.setText((Settings.canDrawOverlays(this)?"✓ Có quyền hiện lớp chặn màn hình":"! Chưa có quyền hiện lớp chặn")+
                "\n"+(FamilyDeviceAdmin.active(this)?"✓ Có quyền khóa quản trị":"– Chưa cấp quyền khóa quản trị")+
                "\n"+(getSystemService(NotificationManager.class).areNotificationsEnabled()?"✓ Thông báo đã bật":"! Thông báo đã tắt"));
            startChild.setText(active?"Theo dõi đang hoạt động":"Bắt đầu theo dõi");
        }
    }
    private interface Task{void execute()throws Exception;}
    private void run(String title,Task t,Runnable ok){
        if(busy){toast("Đang xử lý yêu cầu trước.");return;}
        busy=true;
        ProgressDialog dialog=ProgressDialog.show(this,null,title,true,false);
        work.execute(()->{
            String error=null;
            try{t.execute();}catch(Exception ex){error=ex.getMessage()==null?"Có lỗi xảy ra.":ex.getMessage();}
            String msg=error;
            main.post(()->{
                busy=false;if(isFinishing()||isDestroyed())return;
                dialog.dismiss();
                if(msg==null)ok.run();else new AlertDialog.Builder(this).setTitle("Chưa hoàn thành").setMessage(msg).setPositiveButton("Đóng",null).show();
            });
        });
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
}
