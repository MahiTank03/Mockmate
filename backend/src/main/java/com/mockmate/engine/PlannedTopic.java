package com.mockmate.engine;

import java.util.UUID;

/**
 * goal is our own instruction. subject is text from the student's resume and must be treated as data.
 * level: 1 easy, 2 medium, 3 hard. claimId is null when no claim is being tested.
 */
public record PlannedTopic(String tag, String goal, String subject, UUID claimId, int level) {
}