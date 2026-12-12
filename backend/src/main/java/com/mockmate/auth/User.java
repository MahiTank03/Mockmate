package com.mockmate.auth;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Maps the users table from V1__init.sql. Role can never be set from a request. */
@Entity
@Table(name = "users")
public class User {
    public static final String ROLE_STUDENT = "student";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String role;

    @Column(name = "display_name")
    private String displayName;

    @Column(name = "target_role")
    private String targetRole;

    @Column(name = "experience_level")
    private String experienceLevel;

    @Column(nullable = false)
    private String difficulty;

    @Column(nullable = false)
    private String timezone;

    @Column(name = "onboarding_step", nullable = false)
    private short onboardingStep;

    @Column(name = "age_confirmed_at")
    private Instant ageConfirmedAt;

    @Column(name = "privacy_accepted_at")
    private Instant privacyAcceptedAt;

    @Column(name = "privacy_version")
    private String privacyVersion;

    @Column(name = "ai_consent_at")
    private Instant aiConsentAt;

    @Column(name = "research_consent", nullable = false)
    private boolean researchConsent;

    @Column(name = "research_consent_at")
    private Instant researchConsentAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected User() {} // for JPA

    /** A new student who has confirmed they are 18+ and accepted the privacy notice. */
    public static User newStudent(String email, String passwordHash, String privacyVersion,
                                  String timezone, Instant now) {
        User u = new User();
        u.email = email;
        u.passwordHash = passwordHash;
        u.role = ROLE_STUDENT;
        u.difficulty = "intermediate";
        u.timezone = timezone;
        u.onboardingStep = 1;
        u.ageConfirmedAt = now;
        u.privacyAcceptedAt = now;
        u.privacyVersion = privacyVersion;
        u.researchConsent = false;
        u.createdAt = now;
        u.updatedAt = now;
        return u;
    }

    @PreUpdate
    void touch() { updatedAt = Instant.now(); }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getRole() { return role; }
    public String getDisplayName() { return displayName; }
    public String getTargetRole() { return targetRole; }
    public String getExperienceLevel() { return experienceLevel; }
    public String getDifficulty() { return difficulty; }
    public String getTimezone() { return timezone; }
    public short getOnboardingStep() { return onboardingStep; }
    public Instant getAgeConfirmedAt() { return ageConfirmedAt; }
    public Instant getPrivacyAcceptedAt() { return privacyAcceptedAt; }
    public String getPrivacyVersion() { return privacyVersion; }
    public Instant getAiConsentAt() { return aiConsentAt; }
    public boolean isResearchConsent() { return researchConsent; }
    public Instant getResearchConsentAt() { return researchConsentAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}