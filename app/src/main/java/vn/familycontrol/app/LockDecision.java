package vn.familycontrol.app;
/** Lock only on transition out of a real allowed session, one attempt per grant token. */
final class LockDecision {
    static boolean attempt(String oldState,String state,String token,String attempted,long now,long emergencyUntil){
        return "allowed".equals(oldState)&&!"allowed".equals(state)&&token!=null&&!token.isEmpty()
            &&!token.equals(attempted)&&now>=emergencyUntil;
    }
}
