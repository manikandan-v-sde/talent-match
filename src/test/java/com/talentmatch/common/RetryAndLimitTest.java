package com.talentmatch.common;

import com.talentmatch.common.ratelimit.SlidingWindowLimiter;
import com.talentmatch.common.retry.RetryExecutor;
import com.talentmatch.common.text.TitleDictionary;
import com.talentmatch.resume.SkillDictionary;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetryAndLimitTest {

    @Test
    void retriesThenReturns() {
        AtomicInteger calls = new AtomicInteger();
        String value = RetryExecutor.execute(3, Duration.ofMillis(1), () -> {
            if (calls.incrementAndGet() < 2) {
                throw new IllegalStateException("temporary");
            }
            return "ok";
        });
        assertEquals("ok", value);
        assertEquals(2, calls.get());
    }

    @Test
    void rateLimitRejectsTheThirdCallInsideTheWindow() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        SlidingWindowLimiter limiter = new SlidingWindowLimiter(clock);
        assertTrue(limiter.allow("user", 2, Duration.ofMinutes(1)));
        assertTrue(limiter.allow("user", 2, Duration.ofMinutes(1)));
        assertFalse(limiter.allow("user", 2, Duration.ofMinutes(1)));
    }

    @Test
    void titleSynonymsAndSkillDictionaryAreDeterministic() {
        assertEquals(1.0d, TitleDictionary.similarity("Java Developer", "Backend Engineer"));
        assertTrue(TitleDictionary.similarity("Product Designer", "Backend Engineer") < 0.5d);
        assertTrue(SkillDictionary.normalize("k8s").isPresent());
        assertTrue(SkillDictionary.normalize("not-a-real-skill").isEmpty());
        assertTrue(SkillDictionary.scan("Built services with Java and Spring Boot").stream()
                .anyMatch(skill -> skill.displayName().equals("Java")));
    }
}
