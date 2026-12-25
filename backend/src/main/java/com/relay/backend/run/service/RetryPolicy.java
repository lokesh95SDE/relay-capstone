package com.relay.backend.run.service;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class RetryPolicy {

    private static final long BASE_DELAY_SECONDS = 2;
    private static final long MAX_DELAY_SECONDS = 60;

    public Instant nextRetryTime(int attempts) {
        if (attempts < 1) {
            throw new IllegalArgumentException("Attempts must be at least 1");
        }

        int exponent = Math.min(attempts - 1, 30);
        long exponentialDelay = Math.min(
                BASE_DELAY_SECONDS * (1L << exponent),
                MAX_DELAY_SECONDS
        );

        long maxJitter = Math.max(1, exponentialDelay / 4);
        long jitter = ThreadLocalRandom.current().nextLong(maxJitter + 1);

        long finalDelay = Math.min(
                exponentialDelay + jitter,
                MAX_DELAY_SECONDS
        );

        return Instant.now().plusSeconds(finalDelay);
    }
}
