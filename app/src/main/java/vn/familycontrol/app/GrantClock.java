package vn.familycontrol.app;

/** A grant is a wall-clock session, not screen-on time. Enforce using monotonic time. */
final class GrantClock {
    private boolean known = false;
    private long startElapsed, endElapsed;
    private int minutes;
    public synchronized void update(long createdAt, int delay, int duration, long serverNow, long elapsedNow) {
        if (createdAt <= 0 || serverNow <= 0 || duration < 0 || duration > 1440 || delay < 0 || delay > 1440) {
            clear(); return;
        }
        known = true; minutes = duration;
        startElapsed = elapsedNow + (createdAt + delay * 60000L - serverNow);
        endElapsed = startElapsed + duration * 60000L;
    }
    public synchronized void clear() { known = false; minutes = 0; }
    public synchronized String state(long now) {
        if (!known || minutes == 0) return "locked";
        if (now < startElapsed) return "waiting";
        return now < endElapsed ? "allowed" : "expired";
    }
    public synchronized int remaining(long now) {
        if (!"allowed".equals(state(now))) return 0;
        return (int)Math.min(86400L, Math.max(0L, (endElapsed - now + 999L)/1000L));
    }
}
