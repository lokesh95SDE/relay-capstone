package com.relay.backend.run.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class QueueRecoveryScheduler {

    private final QueueRecoveryService recoveryService;

    public QueueRecoveryScheduler(
            QueueRecoveryService recoveryService
    ) {
        this.recoveryService = recoveryService;
    }

    @Scheduled(fixedDelayString = "${relay.queue.recovery-interval-ms:5000}")
    public void recoverExpiredJobs() {

        int recovered =
                recoveryService.recoverExpiredJobs();

        if (recovered > 0) {
            System.out.println(
                    "Recovered expired queue jobs: " + recovered
            );
        }
    }
}