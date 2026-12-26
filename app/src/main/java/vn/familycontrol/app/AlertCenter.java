package vn.familycontrol.app;
import android.app.*;
import android.content.*;
import org.json.JSONArray;

/** One notification per event, shared by REST polling and optional FCM. */
final class AlertCenter {
    static final String CHANNEL="alerts";
    static void channels(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Cảnh báo và yêu cầu",NotificationManager.IMPORTANCE_HIGH));
    }
    static synchronized void sendOnce(Context c,String event,String title,String message){
        if(event==null||event.isEmpty()||event.length()>250)return;
        SharedPreferences p=c.getSharedPreferences("familyAlertIds",Context.MODE_PRIVATE);
        // Don't remember an alert which couldn't be displayed.
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled())return;
        try{
            JSONArray old=new JSONArray(p.getString("recent","[]"));
            for(int i=0;i<old.length();i++)if(event.equals(old.optString(i)))return;
            channels(c);
            NotificationChannel ch=nm.getNotificationChannel(CHANNEL);
            if(ch!=null&&ch.getImportance()==NotificationManager.IMPORTANCE_NONE)return;
            Intent i=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pi=PendingIntent.getActivity(c,event.hashCode(),i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            nm.notify(event.hashCode(),new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_family)
                .setContentTitle(title).setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message))
                .setContentIntent(pi).setAutoCancel(true).build());
            JSONArray next=new JSONArray();
            for(int j=Math.max(0,old.length()-199);j<old.length();j++)next.put(old.optString(j));
            next.put(event);p.edit().putString("recent",next.toString()).apply();
        }catch(Exception ignored){}
    }
}
