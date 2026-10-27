package com.votingapp.auth.repository;

import com.votingapp.auth.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByLoginId(String loginId);

    boolean existsByLoginId(String loginId);

    /**
     * Look up an account by email. Used by the recovery flow and the new
     * SuperAdminBootstrapSeeder. Returns empty if email is null (SQL
     * semantics: NULL = anything is never true).
     */
    java.util.Optional<UserAccount> findByEmail(String email);

    boolean existsByEmail(String email);
}