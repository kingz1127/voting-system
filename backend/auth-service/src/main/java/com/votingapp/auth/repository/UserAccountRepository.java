package com.votingapp.auth.repository;

import com.votingapp.auth.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByLoginId(String loginId);

    boolean existsByLoginId(String loginId);
}