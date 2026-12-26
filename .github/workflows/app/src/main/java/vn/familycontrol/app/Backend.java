package vn.familycontrol.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Firebase Authentication + Realtime Database REST API. No admin credentials. */
final class Backend {
    static final String ROLE_PARENT = "parent", ROLE_CHILD = "child";
    final SharedPreferences p;
    Backend(Context context) { p = context.getApplicationContext().getSharedPreferences("family", Context.MODE_PRIVATE); }
    static JSONObject json(Object... pairs) {
        JSONObject o=new JSONObject();
        try { for(int i=0;i<pairs.length;i+=2) o.put((String)pairs[i], pairs[i+1]); }
        catch(Exception e) { throw new IllegalArgumentException(e); } return o;
    }
    static JSONObject stamp(){ return json(".sv","timestamp"); }
    static String random(){ return UUID.randomUUID().toString().replace("-",""); }
    static boolean segment(String s){return s!=null && s.matches("[A-Za-z0-9_-]{1,128}");}
    static String enc(String s) throws Exception { return URLEncoder.encode(s,"UTF-8"); }
    String role(){ return p.getString("role",""); }
    String uid(){ return p.getString("uid",""); }
    String family(){ return p.getString("family",""); }
    String device(){ return p.getString("device",""); }
    String path(){ return "families/"+family()+"/devices/"+device(); }
    String devicesPath(){return "families/"+uid()+"/devices";}
    void configure(String key, String url) throws Exception{
        key=key.trim(); url=url.trim().replaceAll("/+$","");
        if(!key.matches("[A-Za-z0-9_-]{15,150}")) throw new Exception("Web API Key không hợp lệ.");
        URI uri=new URI(url);
        String h=uri.getHost();
        if (!"https".equals(uri.getScheme()) || h==null ||
            !(h.endsWith(".firebaseio.com") || h.endsWith(".firebasedatabase.app")) ||
            uri.getUserInfo()!=null || uri.getPort()!=-1 || uri.getQuery()!=null || uri.getFragment()!=null ||
            (uri.getPath()!=null && !uri.getPath().isEmpty())) throw new Exception("Nhập URL HTTPS gốc của Realtime Database.");
        p.edit().putString("api",key).putString("db",url).apply();
    }
    private String key(){return p.getString("api","");}
    private String db(){return p.getString("db","");}
    private static final Object AUTH_LOCK=new Object();
    void loginParent(String email,String pw) throws Exception {
        synchronized(AUTH_LOCK){
            JSONObject data=http("POST","https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key="+enc(key()),
                json("email", email.trim(),"password",pw,"returnSecureToken",true).toString(),"application/json").object();
            saveAuth(data,false);
            p.edit().putString("role",ROLE_PARENT).remove("family").remove("device").apply();
        }
    }
    void pairChild(String code) throws Exception{
        String[] parts=code.trim().split("\\.",-1);
        if(parts.length!=3 || !parts[0].equals("FC1") || !segment(parts[1]) || !parts[2].matches("[a-f0-9]{32}"))
            throw new Exception("Mã ghép nối không đúng. Dùng mã FC1 từ máy bố/mẹ.");
        synchronized(AUTH_LOCK){
            // Reuse a pending anonymous identity after a transient enrollment failure.
            if(!code.trim().equals(p.getString("pendingPair","")) || p.getString("refreshToken","").isEmpty()){
                JSONObject data=http("POST","https://identitytoolkit.googleapis.com/v1/accounts:signUp?key="+enc(key()),
                    json("returnSecureToken",true).toString(),"application/json").object();
                saveAuth(data,false);
                p.edit().putString("pendingPair",code.trim()).apply();
            }
            String target="families/"+parts[1]+"/devices/"+parts[2];
            JSONObject enrolled=null;
            try{enrolled=get(target).object();}catch(Exception ignored){}
            if(enrolled==null || !uid().equals(enrolled.optString("childUid"))){
                put(target+"/childUid",JSONObject.quote(uid()));
                enrolled=get(target).object();
            }
            if(!uid().equals(enrolled.optString("childUid")) || enrolled.optJSONObject("grant")==null)
                throw new Exception("Không thể xác nhận thiết bị.");
            p.edit().putString("role",ROLE_CHILD).putString("family",parts[1]).putString("device",parts[2]).remove("pendingPair").apply();
        }
    }
    private void saveAuth(JSONObject o, boolean refresh) throws Exception{
        String id=o.getString(refresh?"id_token":"idToken");
        String token=o.getString(refresh?"refresh_token":"refreshToken");
        String uid=o.getString(refresh?"user_id":"localId");
        if(!segment(uid))throw new Exception("Tài khoản Firebase không hợp lệ.");
        long seconds=Long.parseLong(o.getString(refresh?"expires_in":"expiresIn"));
        p.edit().putString("idToken",id).putString("refreshToken",token).putString("uid",uid)
            .putLong("tokenExpiry",SystemClock.elapsedRealtime()+Math.max(0,seconds-120)*1000)
            .putLong("tokenIssueElapsed",SystemClock.elapsedRealtime()).apply();
    }
    private String idToken(boolean force) throws Exception{
        synchronized(AUTH_LOCK){
            String token=p.getString("idToken","");
            long now=SystemClock.elapsedRealtime();
            if(!force && !token.isEmpty() && now>=p.getLong("tokenIssueElapsed",Long.MAX_VALUE) && now<p.getLong("tokenExpiry",0)) return token;
            String ref=p.getString("refreshToken","");
            if(ref.isEmpty())throw new Exception("Chưa đăng nhập.");
            JSONObject o=http("POST","https://securetoken.googleapis.com/v1/token?key="+enc(key()),
                "grant_type=refresh_token&refresh_token="+enc(ref),"application/x-www-form-urlencoded").object();
            saveAuth(o,true);
            return p.getString("idToken","");
        }
    }
    Result get(String path) throws Exception {return call("GET",path,null);}
    Result put(String path,String value) throws Exception{return call("PUT",path,value);}
    Result delete(String path) throws Exception{return call("DELETE",path,null);}
    private Result call(String method,String path,String data) throws Exception{
        try {return http(method,db()+"/"+path+".json?auth="+enc(idToken(false)),data,"application/json");}
        catch(HttpError e){
            if(e.code==401) return http(method,db()+"/"+path+".json?auth="+enc(idToken(true)),data,"application/json");
            throw e;
        }
    }
    static JSONObject grant(int minutes,int delay){
        return json("createdAt",stamp(),"minutes",minutes,"delayMinutes",delay,"token",random());
    }
    static final class Result {
        final String body; final long serverTime; final long receiptElapsed;
        Result(String body,long time){this.body=body;this.serverTime=time;this.receiptElapsed=SystemClock.elapsedRealtime();}
        JSONObject object() throws Exception {
            Object o=new JSONTokener(body).nextValue();
            if(o==JSONObject.NULL)return new JSONObject();
            if(o instanceof JSONObject)return (JSONObject)o;
            throw new Exception("Dữ liệu máy chủ không đúng định dạng.");
        }
    }
    private static final class HttpError extends Exception{
        final int code; HttpError(int c,String msg){super(msg);code=c;}
    }
    private static Result http(String method,String url,String payload,String type) throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        try {
            c.setConnectTimeout(9000); c.setReadTimeout(9000); c.setRequestMethod(method);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Accept","application/json");
            c.setUseCaches(false);
            if(payload!=null){
                c.setDoOutput(true);c.setRequestProperty("Content-Type",type+"; charset=UTF-8");
                byte[] b=payload.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(b.length);
                try(OutputStream os=c.getOutputStream()){os.write(b);}
            }
            int status=c.getResponseCode();long date=c.getDate();
            InputStream raw=status>=200&&status<300?c.getInputStream():c.getErrorStream();
            String body="";
            if(raw!=null){ try(InputStream in=raw;ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int len;while((len=in.read(buf))!=-1){
                    out.write(buf,0,len);if(out.size()>1024*1024)throw new Exception("Dữ liệu quá lớn.");
                }
                body=new String(out.toByteArray(),StandardCharsets.UTF_8);
            }}
            if(status<200||status>=300){
                // Never display URLs or tokens. Only a short server error identifier.
                String detail="";
                try{JSONObject error=new JSONObject(body).optJSONObject("error");if(error!=null){
                    String m=error.optString("message",""); if(m.matches("[A-Z0-9_]{1,80}"))detail=" - "+m;
                }}catch(Exception ignored){}
                throw new HttpError(status,"Máy chủ từ chối (HTTP "+status+")"+detail);
            }
            return new Result(body,date);
        } catch(IOException e){throw new Exception("Không kết nối được với Firebase. Kiểm tra Internet và cấu hình.");}
        finally{c.disconnect();}
    }
}
