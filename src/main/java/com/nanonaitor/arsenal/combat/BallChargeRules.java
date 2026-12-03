package com.nanonaitor.arsenal.combat;

/** The Ball and Chain's rules: how spinning charges it, and when a return hit counts as timed. */
public final class BallChargeRules {
    /** Ticks before the ball is back, and after it can be thrown again, that still count as timed. */
    public static final int EARLY_TICKS = 3, LATE_TICKS = 3;

    private BallChargeRules() {}

    /** One more turn of the spin. Only these charges add damage. */
    public static int nextCharge(int current, int maximum, boolean matchingSet) {
        int next=Math.min(maximum,current+1);
        return matchingSet && next==2 ? maximum : next;
    }

    public static boolean inTime(long now, long returnTick, long readyTick) {
        return now >= returnTick - EARLY_TICKS && now <= readyTick + LATE_TICKS;
    }
}
