package com.mockmate.engine;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;

@WebMvcTest(HistoryController.class)
class ErrorResponsesTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    HistoryService history;

    private final AuthenticatedUser caller = new AuthenticatedUser(UUID.randomUUID(), "student");

    @Test
    void anUnknownPathIs404() throws Exception {
        mvc.perform(get("/api/v1/nothing-here").requestAttr(AuthFilter.USER_ATTR, caller))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
    }

    @Test
    void aWordWhereANumberIsExpectedIs400() throws Exception {
        mvc.perform(get("/api/v1/sessions?days=abc").requestAttr(AuthFilter.USER_ATTR, caller))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.field").value("days"));
    }

    @Test
    void theWrongMethodIs405() throws Exception {
        mvc.perform(put("/api/v1/sessions/active").requestAttr(AuthFilter.USER_ATTR, caller))
                .andExpect(status().isMethodNotAllowed());
    }
}