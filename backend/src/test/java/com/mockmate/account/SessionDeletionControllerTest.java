package com.mockmate.account;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.common.ApiException;

@WebMvcTest(SessionDeletionController.class)
class SessionDeletionControllerTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    SessionDeletionService sessions;

    private final UUID userId = UUID.randomUUID();

    private AuthenticatedUser caller() {
        return new AuthenticatedUser(userId, "student");
    }

    @Test
    void deleteAllReturns204() throws Exception {
        mvc.perform(delete("/api/v1/sessions").requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isNoContent());
        verify(sessions).deleteAll(userId);
    }

    @Test
    void deleteOneReturns204() throws Exception {
        UUID id = UUID.randomUUID();
        mvc.perform(delete("/api/v1/sessions/" + id).requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isNoContent());
        verify(sessions).deleteOne(userId, id);
    }

    @Test
    void aMissingOrForeignSessionIs404() throws Exception {
        UUID id = UUID.randomUUID();
        doThrow(ApiException.notFound()).when(sessions).deleteOne(userId, id);
        mvc.perform(delete("/api/v1/sessions/" + id).requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
    }

    @Test
    void aMalformedIdLooksLikeAMissingOne() throws Exception {
        mvc.perform(delete("/api/v1/sessions/not-a-uuid").requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
    }
}