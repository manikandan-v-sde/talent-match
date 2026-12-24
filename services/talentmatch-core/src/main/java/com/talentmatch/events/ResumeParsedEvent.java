package com.talentmatch.events;

public record ResumeParsedEvent(String eventId, String userId, long profileVersion, String occurredAt) {
}
