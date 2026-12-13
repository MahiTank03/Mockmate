package com.mockmate.resume;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeRepository extends JpaRepository<Resume, UUID> {
    Optional<Resume> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);

    /** Always look up by id AND owner, so a foreign id looks exactly like a missing one. */
    Optional<Resume> findByIdAndUserId(UUID id, UUID userId);

    List<Resume> findByUserId(UUID userId);
}