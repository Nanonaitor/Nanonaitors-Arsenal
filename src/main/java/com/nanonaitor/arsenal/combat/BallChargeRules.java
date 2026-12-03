package com.nanonaitor.arsenal.combat;

/** The Ball and Chain's spin charges. */
public final class BallChargeRules {
    private BallChargeRules() {}

    /** One more turn of the spin. Only these charges add damage. */
    public static int nextCharge(int current, int maximum, boolean matchingSet) {
        int next=Math.min(maximum,current+1);
        return matchingSet && next==2 ? maximum : next;
    }
}
