package vn.familycontrol.app;
public class ProtectionTest {
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args){
        check(!Heartbeat.stale(1000,0),"no prior heartbeat");
        check(!Heartbeat.stale(999,1000),"future heartbeat");
        check(!Heartbeat.stale(120999,1000),"119.999 seconds");
        check(Heartbeat.stale(121000,1000),"120 seconds");
        check(Heartbeat.stale(130000,1000),"offline");
        check(!Heartbeat.stale(130000,129999),"reconnected");
        check(!Heartbeat.event("offline","x","1000").equals(Heartbeat.event("offline","x","2000")),"new outage");
        check(LockDecision.attempt("allowed","expired","a","",10,0),"expires");
        check(LockDecision.attempt("allowed","locked","b","a",10,0),"remote command");
        check(!LockDecision.attempt("locked","locked","a","",10,0),"boot locked");
        check(!LockDecision.attempt("expired","expired","a","",10,0),"no loop");
        check(!LockDecision.attempt("allowed","expired","a","a",10,0),"already attempted");
        check(!LockDecision.attempt("allowed","expired","a","",10,20),"emergency");
        check(!LockDecision.attempt("allowed","expired","","",10,0),"unknown grant");
        check(!LockDecision.attempt("allowed","allowed","a","",10,0),"still allowed");
        System.out.println("PASS: 15 heartbeat and lock-transition checks.");
    }
}
