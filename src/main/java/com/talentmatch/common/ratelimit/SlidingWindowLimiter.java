package com.talentmatch.common.ratelimit;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class SlidingWindowLimiter {

    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    public SlidingWindowLimiter(Clock clock) {
        this.clock = clock;
    }

    public boolean allow(String key, int limit, Duration window) {
        if (limit <= 0) {
            return false;
        }
        long now = clock.millis();
        Deque<Long> stamps = windows.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (stamps) {
            long cutoff = now - window.toMillis();
            while (!stamps.isEmpty() && stamps.peekFirst() <= cutoff) {
                stamps.removeFirst();
            }
            if (stamps.size() >= limit) {
                return false;
            }
            stamps.addLast(now);
            return true;
        }
    }
}
