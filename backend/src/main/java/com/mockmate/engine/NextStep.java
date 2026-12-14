package com.mockmate.engine;

/** What happens after an answer is reviewed. */
public record NextStep(Type type, int planIndex) {
    public enum Type { FOLLOW_UP, HINT, NEXT_TOPIC, FINISH }

    static final int MAX_FOLLOW_UPS = 2;

    /**
     * suggestion: follow_up, hint or next_topic (from the AI, may be null).
     * followUps: extra questions already asked on this topic.
     * asked: all questions asked so far, retries not counted.
     */
    public static NextStep decide(String suggestion, int planIndex, int planSize,
                                  int followUps, int asked, int turnCap) {
        if (asked >= turnCap) {
            return new NextStep(Type.FINISH, planIndex);
        }
        int topicsAfter = planSize - planIndex - 1;
        // Keep one turn free for every topic that has not been asked yet.
        boolean roomForExtra = asked + 1 + topicsAfter <= turnCap;
        boolean wantsExtra = "follow_up".equals(suggestion) || "hint".equals(suggestion);

        if (wantsExtra && followUps < MAX_FOLLOW_UPS && roomForExtra) {
            Type type = "hint".equals(suggestion) ? Type.HINT : Type.FOLLOW_UP;
            return new NextStep(type, planIndex);
        }
        if (topicsAfter > 0) {
            return new NextStep(Type.NEXT_TOPIC, planIndex + 1);
        }
        return new NextStep(Type.FINISH, planIndex);
    }
}