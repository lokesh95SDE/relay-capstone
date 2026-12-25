package com.relay.backend.run.service;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class RetryPolicy {

    private static final long BASE_DELAY_SECONDS = 2;
    private static final long MAX_DELAY_SECONDS = 60;

    public Instant nextRetryTime(int attempts) {

        int exponent = Math.max(0, attempts - 1);

        long exponentialDelay = Math.min(
                BASE_DELAY_SECONDS * (1L << Math.min(exponent, 30)),
                MAX_DELAY_SECONDS
        );

        // Add 0–25% jitter.
        long jitter = ThreadLocalRandom.current()
                .nextLong(
                        Math.max(1, exponentialDelay / 4 + 1)
                );

        return Instant.now().plusSeconds(
                exponentialDelay + jitter
        );
    }
}