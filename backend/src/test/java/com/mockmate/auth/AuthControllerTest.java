package com.mockmate.auth;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mockmate.common.ApiException;

@WebMvcTest(AuthController.class)
@Import(SessionCookies.class)
class AuthControllerTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    RegistrationService registration;

    @MockitoBean
    LoginService loginService;

    @MockitoBean
    TokenService tokens;

    private static String loginJson(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void loginSetsAnHttpOnlyCookieAndReturnsSafeUserInfo() throws Exception {
        User user = User.newStudent("aarav@example.com", "$2a$secret-hash", "v1", "Asia/Kolkata", Instant.now());
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        when(loginService.login(eq("aarav@example.com"), eq("correct horse battery"), anyString())).thenReturn(user);
        when(tokens.issue(any(), any(), org.mockito.ArgumentMatchers.anyInt())).thenReturn("fake-token");

        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("aarav@example.com", "correct horse battery")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("aarav@example.com"))
                .andReturn();

        String cookie = result.getResponse().getHeader("Set-Cookie");
        assertThat(cookie).contains("mm_session=fake-token", "HttpOnly", "SameSite=Lax", "Path=/api");
        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("password").doesNotContain("fake-token");
    }

    @Test
    void wrongLoginGives401WithGenericMessageAndNoCookie() throws Exception {
        when(loginService.login(anyString(), anyString(), anyString()))
                .thenThrow(new ApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials",
                        "Email or password is incorrect."));

        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("aarav@example.com", "nope")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("invalid_credentials"))
                .andExpect(jsonPath("$.error.message").value("Email or password is incorrect."))
                .andReturn();

        assertThat(result.getResponse().getHeader("Set-Cookie")).isNull();
    }

    @Test
    void blankPasswordIsAValidationError() throws Exception {
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("aarav@example.com", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation_error"))
                .andExpect(jsonPath("$.error.field").value("password"));
    }

    @Test
    void logoutClearsTheCookie() throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/logout"))
                .andExpect(status().isNoContent())
                .andReturn();

        String cookie = result.getResponse().getHeader("Set-Cookie");
        assertThat(cookie).contains("mm_session=", "Max-Age=0", "HttpOnly");
    }
}