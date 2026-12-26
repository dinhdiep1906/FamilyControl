package vn.familycontrol.app;
public class GrantClockTest {
    private static void check(boolean b,String what){if(!b)throw new AssertionError(what);}
    public static void main(String[] a){
        GrantClock c=new GrantClock();
        check(c.state(0).equals("locked"),"initial lock");
        long server=1000000, elapsed=50000;
        c.update(server,0,1,server,elapsed);
        check(c.state(elapsed).equals("allowed"),"approved session");
        check(c.remaining(elapsed)==60,"60 seconds");
        check(c.remaining(elapsed+59001)==1,"1 second left");
        check(c.state(elapsed+60000).equals("expired"),"expires offline at deadline");
        c.update(server,2,5,server,elapsed);
        check(c.state(elapsed+119999).equals("waiting"),"scheduled waiting");
        check(c.state(elapsed+120000).equals("allowed"),"scheduled open");
        check(c.remaining(elapsed+120000)==300,"scheduled length");
        check(c.state(elapsed+420000).equals("expired"),"scheduled expiry");
        c.update(server,0,0,server,elapsed);
        check(c.state(elapsed).equals("locked"),"remote lock");
        c.update(server,0,15,server+900000,elapsed);
        check(c.state(elapsed).equals("expired"),"old grant does not restart");
        c.update(server,0,15,server,elapsed);
        c.clear();check(c.state(elapsed).equals("locked"),"revoked");
        c.update(server,0,-1,server,elapsed);
        check(c.state(elapsed).equals("locked"),"bad data fails closed");
        System.out.println("PASS: 13 session timing checks.");
    }
}
