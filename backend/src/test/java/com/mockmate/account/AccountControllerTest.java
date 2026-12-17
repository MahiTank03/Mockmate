package com.mockmate.account;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.auth.SessionCookies;
import com.mockmate.auth.User;
import com.mockmate.common.ApiException;

@WebMvcTest(AccountController.class)
@Import(SessionCookies.class)
class AccountControllerTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    AccountService account;

    @MockitoBean
    com.mockmate.auth.TokenService tokens;

    private final UUID id = UUID.randomUUID();

    private AuthenticatedUser caller() {
        return new AuthenticatedUser(id, "student");
    }

    private User user() {
        User u = User.newStudent("mahi@example.com", "$2a$secret-hash", "v1", "Asia/Kolkata", Instant.now());
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    @Test
    void researchToggleReturnsTheUpdatedUser() throws Exception {
        User u = user();
        u.giveAiConsent(true, Instant.now());
        when(account.setResearchConsent(id, true)).thenReturn(u);

        MvcResult result = mvc.perform(put("/api/v1/me/research").requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.researchConsent").value(true))
                .andReturn();
        assertThat(result.getResponse().getContentAsString()).doesNotContain("secret-hash");
    }

    @Test
    void researchToggleNeedsAnAnswer() throws Exception {
        mvc.perform(put("/api/v1/me/research").requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.field").value("enabled"));
    }

    @Test
    void changingThePasswordReturns204() throws Exception {
        when(account.changePassword(eq(id), anyString(), anyString(), anyString())).thenReturn(2);
        when(tokens.issue(id, "student", 2)).thenReturn("new-token");
        mvc.perform(put("/api/v1/me/password").requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"old password here\",\"newPassword\":\"a brand new phrase 2026\"}"))
                .andExpect(status().isNoContent());
        verify(account).changePassword(eq(id), eq("old password here"), eq("a brand new phrase 2026"), anyString());
        verify(tokens).issue(id, "student", 2);
    }

    @Test
    void aBlankCurrentPasswordIsAValidationError() throws Exception {
        mvc.perform(put("/api/v1/me/password").requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"\",\"newPassword\":\"a brand new phrase 2026\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.field").value("currentPassword"));
    }

    @Test
    void aWrongCurrentPasswordShowsTheServiceError() throws Exception {
        doThrow(new ApiException(HttpStatus.BAD_REQUEST, "wrong_password", "That password is incorrect.", "currentPassword"))
                .when(account).changePassword(eq(id), anyString(), anyString(), anyString());

        mvc.perform(put("/api/v1/me/password").requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"not it\",\"newPassword\":\"a brand new phrase 2026\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("wrong_password"))
                .andExpect(jsonPath("$.error.field").value("currentPassword"));
    }

    @Test
    void deletingTheAccountReturns204AndClearsTheLoginCookie() throws Exception {
        MvcResult result = mvc.perform(delete("/api/v1/me").requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"correct horse battery\"}"))
                .andExpect(status().isNoContent())
                .andReturn();

        verify(account).deleteAccount(eq(id), eq("correct horse battery"), anyString());
        assertThat(result.getResponse().getHeader("Set-Cookie")).contains("mm_session=", "Max-Age=0", "HttpOnly");
    }

    @Test
    void deletingTheAccountNeedsAPassword() throws Exception {
        mvc.perform(delete("/api/v1/me").requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.field").value("password"));
    }

    @Test
    void deletingTheAccountWithAWrongPasswordKeepsTheCookie() throws Exception {
        doThrow(new ApiException(HttpStatus.BAD_REQUEST, "wrong_password", "That password is incorrect.", "password"))
                .when(account).deleteAccount(eq(id), anyString(), anyString());

        MvcResult result = mvc.perform(delete("/api/v1/me").requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"not it\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("wrong_password"))
                .andReturn();
        assertThat(result.getResponse().getHeader("Set-Cookie")).isNull();
    }

    @Test
    void aMissingBodyIsABadRequest() throws Exception {
        mvc.perform(delete("/api/v1/me").requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("bad_request"));
    }
}