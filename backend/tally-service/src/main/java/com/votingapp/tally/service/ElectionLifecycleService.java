package com.votingapp.tally.service;

import com.votingapp.common.events.TallyUpdatedEvent;
import com.votingapp.tally.event.TallyUpdatedEventPublisher;
import com.votingapp.tally.repository.TallyEntryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Reacts to an election closing (see ElectionStatusEventConsumer). */
@Service
public class ElectionLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(ElectionLifecycleService.class);

    private final TallyEntryRepository tallyRepo;
    private final TallyAggregationService aggregation;
    private final TallyUpdatedEventPublisher publisher;
    private final ElectionWipeGuard guard;
    private final Clock clock;

    public ElectionLifecycleService(TallyEntryRepository tallyRepo,
                                    TallyAggregationService aggregation,
                                    TallyUpdatedEventPublisher publisher,
                                    ElectionWipeGuard guard,
                                    Clock clock) {
        this.tallyRepo = tallyRepo;
        this.aggregation = aggregation;
        this.publisher = publisher;
        this.guard = guard;
        this.clock = clock;
    }

    /**
     * FORCE-close: the guard is set FIRST so in-flight votes are refused, then
     * the whole chain for the cycle is deleted (tally REST and export become empty).
     */
    @Transactional
    public void onForcedClose(UUID electionCycleId) {
        guard.markWiped(electionCycleId);
        guard.markClosedInCache(electionCycleId);
        int removed = tallyRepo.deleteAllByElectionCycle(electionCycleId);
        log.warn("Tally wiped for force-closed cycle {}: {} chain entries removed", electionCycleId, removed);
    }

    /**
     * Scheduled close: results become public. live-results only reveals counts
     * when it receives resultsPubliclyVisible=true, and no vote arrives after
     * the close to trigger that, so the final counts are re-published here.
     *
     * @return number of offices re-published
     */
    @Transactional(readOnly = true)
    public int onScheduledClose(UUID electionCycleId) {
        if (guard.isWiped(electionCycleId)) {
            return 0; // a force-close already won; never publish results for it
        }
        guard.markClosedInCache(electionCycleId);
        int published = 0;
        for (UUID officeId : tallyRepo.findDistinctOfficeIds(electionCycleId)) {
            var last = tallyRepo.findFirstByElectionCycleIdAndOfficeIdOrderBySequenceNumberDesc(
                    electionCycleId, officeId);
            if (last.isEmpty()) {
                continue;
            }
            var snapshot = aggregation.getTally(electionCycleId, officeId);
            List<TallyUpdatedEvent.CandidateCount> counts = snapshot.candidates().stream()
                    .map(c -> new TallyUpdatedEvent.CandidateCount(c.candidateId(), c.count()))
                    .toList();
            publisher.publish(new TallyUpdatedEvent(
                    electionCycleId, officeId, counts,
                    last.get().getCurrentHash(), Instant.now(clock), true));
            published++;
        }
        log.info("Final results published for closed cycle {}: {} office(s)", electionCycleId, published);
        return published;
    }
}
