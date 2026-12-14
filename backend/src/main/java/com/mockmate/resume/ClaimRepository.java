package com.mockmate.resume;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClaimRepository extends JpaRepository<Claim, UUID> {
    List<Claim> findByResumeIdOrderByCreatedAt(UUID resumeId);

    @Query("select c from Claim c where c.id = :id and c.resumeId in "
            + "(select r.id from Resume r where r.userId = :userId)")
    Optional<Claim> findOwned(@Param("id") UUID id, @Param("userId") UUID userId);
}