package com.mockmate.meta;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MetaController.class)
@TestPropertySource(properties = "mockmate.version=test")
class MetaControllerTest {
    @Autowired MockMvc mvc;

    @Test
    void returnsNameAndVersion() throws Exception {
        mvc.perform(get("/api/v1/meta"))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.name").value("mockmate"))
           .andExpect(jsonPath("$.version").value("test"));
    }
}
