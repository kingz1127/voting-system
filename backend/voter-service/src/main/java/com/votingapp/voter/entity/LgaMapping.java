package com.votingapp.voter.entity;

import com.votingapp.common.enums.NigerianState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "lga_mapping",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_lga_mapping_state_lga",
                columnNames = {"state", "lga"}
        ),
        indexes = @Index(name = "idx_lga_mapping_state", columnList = "state")
)
public class LgaMapping {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 32)
    private NigerianState state;

    @Column(name = "lga", nullable = false, length = 100)
    private String lga;

    @Column(name = "senatorial_district", nullable = false, length = 100)
    private String senatorialDistrict;

    @Column(name = "federal_constituency", nullable = false, length = 100)
    private String federalConstituency;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LgaMapping() {}

    // Getters

    public UUID getId() { return id; }
    public NigerianState getState() { return state; }
    public String getLga() { return lga; }
    public String getSenatorialDistrict() { return senatorialDistrict; }
    public String getFederalConstituency() { return federalConstituency; }
    public Instant getCreatedAt() { return createdAt; }
}