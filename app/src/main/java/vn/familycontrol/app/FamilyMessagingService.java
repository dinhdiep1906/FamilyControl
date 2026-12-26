package vn.familycontrol.app;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Map;

/** Data-only messages: validate family/role first, then display the notification. */
public class FamilyMessagingService extends FirebaseMessagingService {
    @Override public void onNewToken(String token){
        PushRegistration.saveToken(this,token);
        if(MonitorService.instance!=null)MonitorService.instance.refreshSoon();
    }
    @Override public void onMessageReceived(RemoteMessage message){
        Backend b=new Backend(this);
        Map<String,String> d=message.getData();
        if(!PushRegistration.configured(b)||!b.uid().equals(d.get("family")))return;
        String kind=d.get("kind"),event=d.get("event"),name=d.get("name");
        if(event==null||name==null||name.length()>80||kind==null)return;
        if("request".equals(kind)){
            String mins=d.get("minutes");
            if(mins==null||!mins.matches("[0-9]{1,3}"))return;
            AlertCenter.sendOnce(this,event,name+" xin thêm thời gian","Yêu cầu "+mins+" phút. Mở ứng dụng để quyết định.");
        }else if("expired".equals(kind)){
            AlertCenter.sendOnce(this,event,name+" đã hết giờ","Thiết bị đã báo hết thời gian cấp phép.");
        }else if("offline".equals(kind)){
            AlertCenter.sendOnce(this,event,name+" chưa kết nối","Không nhận được trạng thái mới. Kiểm tra mạng, pin hoặc dịch vụ theo dõi.");
        }
        if(MonitorService.instance!=null)MonitorService.instance.refreshSoon();
    }
}
