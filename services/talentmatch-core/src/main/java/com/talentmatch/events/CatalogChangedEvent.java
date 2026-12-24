package com.talentmatch.events;

public record CatalogChangedEvent(String eventId, long catalogVersion, int activeJobs, String occurredAt) {
}
