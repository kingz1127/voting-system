package com.votingapp.identity.repository;

import com.votingapp.identity.entity.IdentityRegistration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface IdentityRegistrationRepository
        extends JpaRepository<IdentityRegistration, UUID> {

    Optional<IdentityRegistration> findByAppIdentityNumber(String appIdentityNumber);

    boolean existsByAppIdentityNumber(String appIdentityNumber);
}