package com.mockmate.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class NextStepTest {
    @Test
    void followUpAndHintAreAllowed() {
        assertEquals(new NextStep(NextStep.Type.FOLLOW_UP, 0), NextStep.decide("follow_up", 0, 9, 0, 1, 16));
        assertEquals(new NextStep(NextStep.Type.HINT, 0), NextStep.decide("hint", 0, 9, 1, 2, 16));
    }

    @Test
    void thirdFollowUpMovesOn() {
        assertEquals(new NextStep(NextStep.Type.NEXT_TOPIC, 1), NextStep.decide("follow_up", 0, 9, 2, 3, 16));
    }

    @Test
    void turnsAreKeptForRemainingTopics() {
        assertEquals(new NextStep(NextStep.Type.NEXT_TOPIC, 4), NextStep.decide("follow_up", 3, 9, 1, 11, 16));
    }

    @Test
    void finishesAtLastTopicOrTurnCap() {
        assertEquals(NextStep.Type.FINISH, NextStep.decide("next_topic", 8, 9, 0, 12, 16).type());
        assertEquals(NextStep.Type.FINISH, NextStep.decide("follow_up", 2, 9, 0, 16, 16).type());
    }

    @Test
    void alwaysAskingForMoreStillCoversEveryTopicAndStops() {
        int index = 0;
        int followUps = 0;
        int asked = 1;
        while (true) {
            NextStep step = NextStep.decide("follow_up", index, 9, followUps, asked, 16);
            if (step.type() == NextStep.Type.FINISH) {
                break;
            }
            asked++;
            if (step.type() == NextStep.Type.NEXT_TOPIC) {
                index = step.planIndex();
                followUps = 0;
            } else {
                followUps++;
            }
        }
        assertEquals(8, index);
        assertEquals(16, asked);
    }
}