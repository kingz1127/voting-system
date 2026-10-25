package com.votingapp.common.constants;

/**
 * Kafka topic names, single authoritative list.
 *
 * Naming: lowercase, dot-separated, <domain>.<event>.
 *
 * The allow-list nature of this class is deliberate:
 *
 *   - Notification Service subscribes only to NOTIFICATION_REQUESTED.
 *   - Audit Service subscribes only to AUDIT_LOG.
 *   - Neither ever subscribes to VOTE_CAST or TALLY_UPDATED.
 *
 * A later architecture test will enforce that no service declares a
 * consumer on VOTE_CAST other than Tally Service.
 */
public final class KafkaTopics {

    private KafkaTopics() {
        // constants only
    }

    public static final String IDENTITY_ISSUED         = "identity.issued";
    public static final String VOTER_VERIFIED          = "voter.verified";
    public static final String ADMIN_ASSIGNED          = "admin.assigned";
    public static final String ELECTION_STATUS_CHANGED = "election.status-changed";
    public static final String CANDIDATE_APPROVED      = "candidate.approved";
    public static final String VOTE_CAST               = "vote.cast";
    public static final String TALLY_UPDATED           = "tally.updated";
    public static final String RECOVERY_REQUESTED      = "recovery.requested";
    public static final String NOTIFICATION_REQUESTED  = "notification.requested";
    public static final String AUDIT_LOG               = "audit.log";

}