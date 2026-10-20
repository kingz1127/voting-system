package com.votingapp.election.repository;

import com.votingapp.election.entity.Party;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PartyRepository extends JpaRepository<Party, UUID> {
    Optional<Party> findByName(String name);
    Optional<Party> findByAbbreviation(String abbreviation);
    boolean existsByName(String name);
    boolean existsByAbbreviation(String abbreviation);
}