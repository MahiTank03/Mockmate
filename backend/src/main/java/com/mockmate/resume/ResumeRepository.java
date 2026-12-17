package com.mockmate.resume;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResumeRepository extends JpaRepository<Resume, UUID> {
    Optional<Resume> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);

    /** Always look up by id AND owner, so a foreign id looks exactly like a missing one. */
    Optional<Resume> findByIdAndUserId(UUID id, UUID userId);

    List<Resume> findByUserId(UUID userId);

    // The parsed column is JSONB. Native queries keep us independent of JSON mapping details.

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE resumes SET parsed = CAST(:json AS jsonb), parse_status = 'parsed', confirmed = false, "
            + "confirmed_at = NULL WHERE id = :id AND user_id = :userId", nativeQuery = true)
    int saveParsed(@Param("id") UUID id, @Param("userId") UUID userId, @Param("json") String json);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE resumes SET parse_status = 'failed', confirmed = false, confirmed_at = NULL "
            + "WHERE id = :id AND user_id = :userId", nativeQuery = true)
    int markFailed(@Param("id") UUID id, @Param("userId") UUID userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE resumes SET parsed = CAST(:json AS jsonb), parse_status = 'parsed', confirmed = true, "
            + "confirmed_at = now() WHERE id = :id AND user_id = :userId", nativeQuery = true)
    int saveConfirmed(@Param("id") UUID id, @Param("userId") UUID userId, @Param("json") String json);

    @Query(value = "SELECT CAST(parsed AS text) FROM resumes WHERE id = :id AND user_id = :userId", nativeQuery = true)
    Optional<String> findParsedJson(@Param("id") UUID id, @Param("userId") UUID userId);

    /** Removes the claim text and results copied into this user's sessions. Used by "Delete resume". */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM claim_status WHERE session_id IN (SELECT id FROM sessions WHERE user_id = :userId)",
            nativeQuery = true)
    int deleteClaimResults(@Param("userId") UUID userId);
}