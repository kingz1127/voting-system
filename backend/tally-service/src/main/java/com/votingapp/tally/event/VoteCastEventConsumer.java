package com.votingapp.tally.event;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.VoteCastEvent;
import com.votingapp.tally.service.ElectionWipeGuard;
import com.votingapp.tally.service.TallyAggregationService;
import com.votingapp.tally.service.VoteDecryptionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Consumes vote.cast events from Kafka and delegates to TallyAggregationService.
 *
 * Consumer group: "tally-service" (set in application.yml).
 * Manual ack mode: ack is committed only after processing succeeds.
 * If processing throws, the offset is not committed and the event is
 * redelivered (Kafka's default behavior). The aggregation service is
 * idempotent, so redelivery is safe.
 *
 * On VoteDecryptionException: log ERROR, do NOT ack (so the event is
 * retried), but after max retries Kafka will route to DLQ if configured.
 * For now, there is no DLQ — the event is retried indefinitely until
 * the operator intervenes. A batch 7.3 addition will add dead-letter
 * handling.
 */
@Component
public class VoteCastEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(VoteCastEventConsumer.class);

    private final TallyAggregationService aggregation;
    private final ElectionWipeGuard wipeGuard;

    public VoteCastEventConsumer(TallyAggregationService aggregation, ElectionWipeGuard wipeGuard) {
        this.aggregation = aggregation;
        this.wipeGuard = wipeGuard;
    }

    @KafkaListener(
            topics = KafkaTopics.VOTE_CAST,
            groupId = "tally-service",
            properties = {
                    "spring.json.use.type.headers=false",
                    "spring.json.value.default.type=com.votingapp.common.events.VoteCastEvent"
            }
    )
    public void onVoteCast(VoteCastEvent event, Acknowledgment ack) {
        try {
            if (wipeGuard.isWiped(event.electionCycleId())) {
                // The cycle was force-closed and wiped: drop in-flight votes instead of recounting them.
                log.warn("Dropping vote for wiped cycle {} (ballotToken={})",
                        event.electionCycleId(), event.ballotToken());
                ack.acknowledge();
                return;
            }
            boolean counted = aggregation.processVote(event);
            if (counted) {
                log.info("Vote counted: ballotToken={} office={} cycle={}",
                        event.ballotToken(), event.officeId(), event.electionCycleId());
            } else {
                log.debug("Vote was duplicate: ballotToken={}", event.ballotToken());
            }
            ack.acknowledge();
        } catch (VoteDecryptionService.VoteDecryptionException e) {
            log.error("Decryption failed for ballotToken={}: {}",
                    event.ballotToken(), e.getMessage(), e);
            // Do NOT ack — let Kafka retry. A batch 7.4 DLQ addition will
            // route these to a separate topic for operator intervention.
        } catch (RuntimeException e) {
            log.error("Unexpected error processing ballotToken={}: {}",
                    event.ballotToken(), e.getMessage(), e);
            // Do NOT ack — Kafka retries.
        }
    }
}
