package com.mockmate.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    @Query("select u.tokenVersion from User u where u.id = :id")
    Optional<Integer> findTokenVersion(@Param("id") UUID id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update User u set u.passwordHash = :hash, u.tokenVersion = u.tokenVersion + 1, u.updatedAt = :now "
            + "where u.id = :id")
    int updatePasswordHash(@Param("id") UUID id, @Param("hash") String hash, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update User u set u.researchConsent = :enabled, u.researchConsentAt = :consentAt, u.updatedAt = :now "
            + "where u.id = :id")
    int updateResearchConsent(@Param("id") UUID id, @Param("enabled") boolean enabled,
                              @Param("consentAt") Instant consentAt, @Param("now") Instant now);
}