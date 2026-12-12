package com.mockmate.profile;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.when;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.auth.User;
import com.mockmate.auth.UserRepository;

@WebMvcTest(MeController.class)
class MeControllerTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    UserRepository users;

    private User userWithId(UUID id) {
        User u = User.newStudent("aarav@example.com", "$2a$secret-hash", "v1", "Asia/Kolkata", Instant.now());
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    @Test
    void returnsTheLoggedInUserWithoutThePasswordHash() throws Exception {
        UUID id = UUID.randomUUID();
        when(users.findById(id)).thenReturn(Optional.of(userWithId(id)));

        MvcResult result = mvc.perform(get("/api/v1/me")
                        .requestAttr(AuthFilter.USER_ATTR, new AuthenticatedUser(id, "student")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("aarav@example.com"))
                .andExpect(jsonPath("$.role").value("student"))
                .andExpect(jsonPath("$.difficulty").value("intermediate"))
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("password").doesNotContain("secret-hash");
    }

    @Test
    void validTokenForADeletedUserIsRejected() throws Exception {
        UUID id = UUID.randomUUID();
        when(users.findById(id)).thenReturn(Optional.empty());

        mvc.perform(get("/api/v1/me")
                        .requestAttr(AuthFilter.USER_ATTR, new AuthenticatedUser(id, "student")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("unauthorized"));
    }
}