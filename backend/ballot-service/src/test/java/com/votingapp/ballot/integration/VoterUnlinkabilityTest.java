package com.votingapp.ballot.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=localhost:9092",
        "app.outbox.poll-interval-ms=999999999"
})
class VoterUnlinkabilityTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("ballot")
                    .withUsername("voting")
                    .withPassword("voting");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired JdbcTemplate jdbc;

    private Set<String> columnsOf(String table) {
        List<String> cols = jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns " +
                        "WHERE table_schema = 'public' AND table_name = ?",
                String.class, table);
        return cols.stream().map(String::toLowerCase).collect(Collectors.toSet());
    }

    @Test
    void votesTableHasNoVoterIdentityColumn() {
        Set<String> cols = columnsOf("votes");
        for (String forbidden : List.of(
                "voter_id", "user_id", "app_identity_number",
                "device_id", "ip_address", "session_id")) {
            assertFalse(cols.contains(forbidden),
                    "votes table must not contain column '" + forbidden
                            + "'. Found columns: " + cols);
        }
    }

    @Test
    void votesTableHasNoPlaintextCandidateChoice() {
        Set<String> cols = columnsOf("votes");
        for (String forbidden : List.of(
                "candidate_id", "candidate", "choice", "plaintext_choice",
                "decrypted_choice", "selected_candidate")) {
            assertFalse(cols.contains(forbidden),
                    "votes table must not contain column '" + forbidden
                            + "' — the vote choice must be stored only as encrypted_choice. "
                            + "Found columns: " + cols);
        }
    }

    @Test
    void voterBallotStatusTableHasNoVoteReference() {
        Set<String> cols = columnsOf("voter_ballot_status");
        for (String forbidden : List.of(
                "ballot_token", "vote_id", "encrypted_choice", "candidate_id")) {
            assertFalse(cols.contains(forbidden),
                    "voter_ballot_status must not contain column '" + forbidden
                            + "'. Found columns: " + cols);
        }
    }

    @Test
    void noForeignKeyLinksVotesAndVoterBallotStatus() {
        Integer fkCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.table_constraints " +
                        "WHERE constraint_schema = 'public' " +
                        "AND constraint_type = 'FOREIGN KEY' " +
                        "AND table_name IN ('votes', 'voter_ballot_status')",
                Integer.class);
        assertTrue(fkCount != null && fkCount == 0,
                "No foreign keys should exist on votes or voter_ballot_status. Found: " + fkCount);
    }
}