package com.votingapp.tally.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Value;

import java.time.Instant;
import java.util.UUID;

public class ProcessedBallotRepositoryCustomImpl implements ProcessedBallotRepositoryCustom {

    @PersistenceContext
    private EntityManager em;

    private final String insertSql;

    public ProcessedBallotRepositoryCustomImpl(
            @Value("${spring.jpa.properties.hibernate.default_schema:}") String defaultSchema) {
        String schema = defaultSchema == null ? "" : defaultSchema.trim();
        if (!schema.isEmpty() && !schema.matches("[a-zA-Z_][a-zA-Z0-9_]*")) {
            throw new IllegalArgumentException("Invalid hibernate.default_schema: " + schema);
        }
        String table = schema.isEmpty() ? "processed_ballots" : schema + ".processed_ballots";
        this.insertSql = "INSERT INTO " + table + " (ballot_token, processed_at) "
                + "VALUES (:token, :processedAt) "
                + "ON CONFLICT (ballot_token) DO NOTHING";
    }

    @Override
    public int insertIfNotExists(UUID token, Instant processedAt) {
        return em.createNativeQuery(insertSql)
                .setParameter("token", token)
                .setParameter("processedAt", processedAt)
                .executeUpdate();
    }
}
