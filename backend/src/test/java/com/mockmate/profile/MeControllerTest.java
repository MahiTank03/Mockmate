package com.mockmate.profile;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.auth.User;
import com.mockmate.common.ApiException;

@WebMvcTest(MeController.class)
class MeControllerTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    ProfileService profile;

    private User userWithId(UUID id) {
        User u = User.newStudent("aarav@example.com", "$2a$secret-hash", "v1", "Asia/Kolkata", Instant.now());
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    private static AuthenticatedUser caller(UUID id) {
        return new AuthenticatedUser(id, "student");
    }

    private static String profileJson(String targetRole, String difficulty) {
        return "{\"displayName\":\"Aarav Rao\",\"targetRole\":\"" + targetRole
                + "\",\"experienceLevel\":\"student\",\"difficulty\":\"" + difficulty + "\"}";
    }

    @Test
    void returnsTheLoggedInUserWithoutThePasswordHash() throws Exception {
        UUID id = UUID.randomUUID();
        when(profile.get(id)).thenReturn(userWithId(id));

        MvcResult result = mvc.perform(get("/api/v1/me").requestAttr(AuthFilter.USER_ATTR, caller(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("aarav@example.com"))
                .andExpect(jsonPath("$.role").value("student"))
                .andExpect(jsonPath("$.difficulty").value("intermediate"))
                .andExpect(jsonPath("$.onboardingStep").value(1))
                .andExpect(jsonPath("$.aiConsentGiven").value(false))
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("password").doesNotContain("secret-hash");
    }

    @Test
    void validTokenForADeletedUserIsRejected() throws Exception {
        UUID id = UUID.randomUUID();
        when(profile.get(id)).thenThrow(
                new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Please log in to continue."));

        mvc.perform(get("/api/v1/me").requestAttr(AuthFilter.USER_ATTR, caller(id)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("unauthorized"));
    }

    @Test
    void savingTheProfileReturnsTheUpdatedUser() throws Exception {
        UUID id = UUID.randomUUID();
        User updated = userWithId(id);
        updated.updateProfile("Aarav Rao", "Backend developer", "student", "advanced");
        when(profile.updateProfile(eq(id), any(UpdateProfileRequest.class))).thenReturn(updated);

        mvc.perform(put("/api/v1/me").requestAttr(AuthFilter.USER_ATTR, caller(id))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson("Backend developer", "advanced")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetRole").value("Backend developer"))
                .andExpect(jsonPath("$.difficulty").value("advanced"))
                .andExpect(jsonPath("$.onboardingStep").value(2));
    }

    @Test
    void blankTargetRoleIsAValidationError() throws Exception {
        mvc.perform(put("/api/v1/me").requestAttr(AuthFilter.USER_ATTR, caller(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson("   ", "advanced")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation_error"))
                .andExpect(jsonPath("$.error.field").value("targetRole"));
    }

    @Test
    void unknownDifficultyIsAValidationError() throws Exception {
        mvc.perform(put("/api/v1/me").requestAttr(AuthFilter.USER_ATTR, caller(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson("Backend developer", "expert")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.field").value("difficulty"));
    }

    @Test
    void consentMustBeTrue() throws Exception {
        mvc.perform(post("/api/v1/me/consent").requestAttr(AuthFilter.USER_ATTR, caller(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aiProcessing\":false,\"researchConsent\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.field").value("aiProcessing"));
    }

    @Test
    void givingConsentReturnsTheUpdatedUser() throws Exception {
        UUID id = UUID.randomUUID();
        User consented = userWithId(id);
        consented.giveAiConsent(false, Instant.now());
        when(profile.giveConsent(eq(id), any(ConsentRequest.class))).thenReturn(consented);

        mvc.perform(post("/api/v1/me/consent").requestAttr(AuthFilter.USER_ATTR, caller(id))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aiProcessing\":true,\"researchConsent\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiConsentGiven").value(true))
                .andExpect(jsonPath("$.onboardingStep").value(3));
    }

    @Test
    void finishingWithoutConsentGives409() throws Exception {
        UUID id = UUID.randomUUID();
        when(profile.finishOnboarding(id)).thenThrow(
                new ApiException(HttpStatus.CONFLICT, "consent_required", "Please accept the privacy and AI notice first."));

        mvc.perform(post("/api/v1/me/onboarding/finish").requestAttr(AuthFilter.USER_ATTR, caller(id)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("consent_required"));
    }
}