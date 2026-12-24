package com.talentmatch.common.retry;

import java.time.Duration;
import java.util.function.Supplier;

public final class RetryExecutor {

    private RetryExecutor() {
    }

    public static <T> T execute(int attempts, Duration initialDelay, Supplier<T> action) {
        if (attempts < 1) {
            throw new IllegalArgumentException("attempts must be at least 1");
        }
        RuntimeException last = null;
        Duration delay = initialDelay == null ? Duration.ZERO : initialDelay;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return action.get();
            } catch (RuntimeException ex) {
                last = ex;
                if (attempt == attempts || delay.isZero() || delay.isNegative()) {
                    continue;
                }
                try {
                    Thread.sleep(delay.toMillis());
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw ex;
                }
                delay = delay.multipliedBy(2);
            }
        }
        throw last == null ? new IllegalStateException("Retry failed") : last;
    }
}
