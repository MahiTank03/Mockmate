package com.mockmate.profile;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import com.mockmate.auth.User;
import com.mockmate.auth.UserRepository;
import com.mockmate.common.ApiException;
import com.mockmate.support.MutableClock;

class ProfileServiceTest {
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-12T10:00:00Z"));
    private final UserRepository users = Mockito.mock(UserRepository.class);
    private final ProfileService service = new ProfileService(users, clock);
    private final UUID id = UUID.randomUUID();
    private User user;

    @BeforeEach
    void setUp() {
        user = User.newStudent("aarav@example.com", "hash", "v1", "Asia/Kolkata", clock.instant());
        ReflectionTestUtils.setField(user, "id", id);
        Mockito.when(users.findById(id)).thenReturn(Optional.of(user));
    }

    private static UpdateProfileRequest profile(String name) {
        return new UpdateProfileRequest(name, "  Backend developer ", "student", "advanced");
    }

    @Test
    void savingTheProfileTrimsTextAndMovesToTheConsentStep() {
        User saved = service.updateProfile(id, profile("  Aarav Rao "));
        assertThat(saved.getDisplayName()).isEqualTo("Aarav Rao");
        assertThat(saved.getTargetRole()).isEqualTo("Backend developer");
        assertThat(saved.getExperienceLevel()).isEqualTo("student");
        assertThat(saved.getDifficulty()).isEqualTo("advanced");
        assertThat(saved.getOnboardingStep()).isEqualTo((short) 2);
    }

    @Test
    void blankNameIsStoredAsNull() {
        assertThat(service.updateProfile(id, profile("   ")).getDisplayName()).isNull();
    }

    @Test
    void editingTheProfileLaterNeverMovesTheStepBack() {
        service.giveConsent(id, new ConsentRequest(true, false));
        service.updateProfile(id, profile("Aarav"));
        assertThat(user.getOnboardingStep()).isEqualTo((short) 3);
    }

    @Test
    void consentStoresTheTimeAndTheResearchChoice() {
        User saved = service.giveConsent(id, new ConsentRequest(true, true));
        assertThat(saved.getAiConsentAt()).isEqualTo(clock.instant());
        assertThat(saved.isResearchConsent()).isTrue();
        assertThat(saved.getResearchConsentAt()).isEqualTo(clock.instant());
        assertThat(saved.getOnboardingStep()).isEqualTo((short) 3);
    }

    @Test
    void finishingWithoutConsentIsRejected() {
        ApiException e = assertThrows(ApiException.class, () -> service.finishOnboarding(id));
        assertThat(e.status()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(e.code()).isEqualTo("consent_required");
    }

    @Test
    void finishingAfterConsentCompletesOnboarding() {
        service.giveConsent(id, new ConsentRequest(true, false));
        assertThat(service.finishOnboarding(id).getOnboardingStep()).isEqualTo((short) 4);
    }

    @Test
    void unknownUserIsUnauthorized() {
        UUID other = UUID.randomUUID();
        Mockito.when(users.findById(other)).thenReturn(Optional.empty());
        ApiException e = assertThrows(ApiException.class, () -> service.get(other));
        assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}