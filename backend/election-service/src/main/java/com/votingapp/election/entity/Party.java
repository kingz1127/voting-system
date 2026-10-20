package com.votingapp.election.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "party",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_party_name", columnNames = "name"),
                @UniqueConstraint(name = "uk_party_abbreviation", columnNames = "abbreviation")
        }
)
public class Party {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "abbreviation", nullable = false, length = 20)
    private String abbreviation;

    @Column(name = "logo_ref", length = 500)
    private String logoRef;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Party() {}

    public Party(String name, String abbreviation, String logoRef, Instant now) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is required");
        }
        if (abbreviation == null || abbreviation.isBlank()) {
            throw new IllegalArgumentException("abbreviation is required");
        }
        if (name.length() > 200) {
            throw new IllegalArgumentException("name must be at most 200 characters");
        }
        if (abbreviation.length() > 20) {
            throw new IllegalArgumentException("abbreviation must be at most 20 characters");
        }
        this.name = name.trim();
        this.abbreviation = abbreviation.trim();
        this.logoRef = logoRef;
        this.createdAt = now;
        this.updatedAt = now;
    }

    // Getters

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getAbbreviation() { return abbreviation; }
    public String getLogoRef() { return logoRef; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }

    // Mutators

    public void setLogoRef(String logoRef, Instant now) {
        this.logoRef = logoRef;
        this.updatedAt = now;
    }
}