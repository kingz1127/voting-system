package com.votingapp.election.scheduler;

import com.votingapp.election.service.ElectionCycleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs every 60 seconds and applies scheduled transitions:
 *   - SCHEDULED → ACTIVE when start time has passed
 *   - ACTIVE → CLOSED when end time has passed
 *
 * The transitions are performed by atomic bulk UPDATEs in the repository
 * (ElectionCycleRepository.activateScheduledElections and
 * closeDueActiveElections), so this job is safe to run on multiple
 * instances concurrently.
 *
 * The fixedDelay is 60 seconds. A more aggressive interval (e.g. 5s)
 * reduces delay between end time and closure; a lazier interval (e.g. 5m)
 * reduces database load. 60s is a reasonable middle. Adjust in application.yml
 * if election-close precision needs to be tighter.
 */
@Component
public class ElectionCloseJob {

    private static final Logger log = LoggerFactory.getLogger(ElectionCloseJob.class);

    private final ElectionCycleService service;

    public ElectionCloseJob(ElectionCycleService service) {
        this.service = service;
    }

    @Scheduled(fixedDelay = 60_000L, initialDelay = 10_000L)
    public void runScheduledTransitions() {
        try {
            ElectionCycleService.ClosureSummary summary = service.runScheduledTransitions();
            if (summary.activated() > 0 || summary.closed() > 0) {
                log.info("Election close job: activated={} closed={}",
                        summary.activated(), summary.closed());
            }
        } catch (RuntimeException ex) {
            // Do not let a job failure kill the scheduler. Log and retry next cycle.
            log.error("Election close job failed", ex);
        }
    }
}