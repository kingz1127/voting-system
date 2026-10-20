package com.votingapp.election.entity;

import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.OfficeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "office",
        indexes = {
                @Index(name = "idx_office_election_cycle", columnList = "election_cycle_id"),
                @Index(name = "idx_office_jurisdiction",
                        columnList = "jurisdiction_level, jurisdiction_value")
        }
)
public class Office {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "election_cycle_id", nullable = false, updatable = false)
    private ElectionCycle electionCycle;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 32)
    private OfficeType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "jurisdiction_level", nullable = false, length = 32)
    private JurisdictionLevel jurisdictionLevel;

    @Column(name = "jurisdiction_value", nullable = false, length = 200)
    private String jurisdictionValue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Office() {}

    public Office(ElectionCycle electionCycle,
                  OfficeType type,
                  JurisdictionLevel jurisdictionLevel,
                  String jurisdictionValue,
                  Instant now) {
        if (electionCycle == null) {
            throw new IllegalArgumentException("electionCycle is required");
        }
        if (type == null) {
            throw new IllegalArgumentException("type is required");
        }
        if (jurisdictionLevel == null) {
            throw new IllegalArgumentException("jurisdictionLevel is required");
        }
        if (jurisdictionValue == null || jurisdictionValue.isBlank()) {
            throw new IllegalArgumentException("jurisdictionValue is required");
        }
        if (jurisdictionValue.length() > 200) {
            throw new IllegalArgumentException("jurisdictionValue must be at most 200 characters");
        }
        JurisdictionLevel expected = expectedJurisdictionLevel(type);
        if (jurisdictionLevel != expected) {
            throw new IllegalArgumentException(
                    "Office type " + type + " requires jurisdiction level " + expected
                            + ", not " + jurisdictionLevel);
        }
        this.electionCycle = electionCycle;
        this.type = type;
        this.jurisdictionLevel = jurisdictionLevel;
        this.jurisdictionValue = jurisdictionValue.trim();
        this.createdAt = now;
        this.updatedAt = now;
    }

    private static JurisdictionLevel expectedJurisdictionLevel(OfficeType type) {
        return switch (type) {
            case PRESIDENT -> JurisdictionLevel.NATIONAL;
            case GOVERNOR -> JurisdictionLevel.STATE;
            case SENATOR -> JurisdictionLevel.SENATORIAL_DISTRICT;
            case HOUSE_OF_REPS -> JurisdictionLevel.FEDERAL_CONSTITUENCY;
            case CHAIRMAN -> JurisdictionLevel.LGA;
            case COUNCILLOR -> JurisdictionLevel.WARD;
        };
    }

    public UUID getId() { return id; }
    public ElectionCycle getElectionCycle() { return electionCycle; }
    public OfficeType getType() { return type; }
    public JurisdictionLevel getJurisdictionLevel() { return jurisdictionLevel; }
    public String getJurisdictionValue() { return jurisdictionValue; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}