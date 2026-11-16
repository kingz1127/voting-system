package com.votingapp.auth.repository;

import com.votingapp.auth.entity.UserAccount;
import com.votingapp.common.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByLoginId(String loginId);

    boolean existsByLoginId(String loginId);

    Optional<UserAccount> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<UserAccount> findByAppIdentityNumber(String appIdentityNumber);

    List<UserAccount> findByRole(UserRole role);
}