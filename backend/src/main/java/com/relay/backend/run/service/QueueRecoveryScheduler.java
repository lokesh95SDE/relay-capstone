package com.relay.backend.run.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class QueueRecoveryScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(QueueRecoveryScheduler.class);

    private final QueueRecoveryService recoveryService;

    public QueueRecoveryScheduler(QueueRecoveryService recoveryService) {
        this.recoveryService = recoveryService;
    }

    @Scheduled(fixedDelayString = "${relay.queue.recovery-interval-ms:5000}")
    public void recoverExpiredJobs() {
        try {
            int recovered = recoveryService.recoverExpiredJobs();
            if (recovered > 0) {
                log.info("Recovered {} expired queue jobs", recovered);
            }
        } catch (Exception exception) {
            log.error("Queue lease recovery failed", exception);
        }
    }
}
