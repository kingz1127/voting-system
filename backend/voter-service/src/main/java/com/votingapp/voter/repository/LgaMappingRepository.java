package com.votingapp.voter.repository;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.entity.LgaMapping;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface LgaMappingRepository extends JpaRepository<LgaMapping, UUID> {

    Optional<LgaMapping> findByStateAndLga(NigerianState state, String lga);
}