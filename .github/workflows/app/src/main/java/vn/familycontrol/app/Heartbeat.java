package vn.familycontrol.app;
final class Heartbeat {
    static final long STALE_MS=120000L;
    static boolean stale(long serverNow,long lastSeen){
        return lastSeen>0&&serverNow>=lastSeen&&serverNow-lastSeen>=STALE_MS;
    }
    static String event(String kind,String device,String value){return kind+":"+device+":"+value;}
}
