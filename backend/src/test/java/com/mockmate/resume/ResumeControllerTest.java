package com.mockmate.resume;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.common.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ResumeController.class)
class ResumeControllerTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    ResumeService service;

    private final UUID userId = UUID.randomUUID();

    private AuthenticatedUser caller() {
        return new AuthenticatedUser(userId, "student");
    }

    private Resume resumeWithId(UUID id) {
        Resume r = Resume.uploaded(userId, "0123456789abcdef0123456789abcdef.pdf", Instant.now());
        ReflectionTestUtils.setField(r, "id", id);
        return r;
    }

    private static MockMultipartFile pdfFile() {
        return new MockMultipartFile("file", "resume.pdf", "application/pdf",
                "%PDF-1.7 fake".getBytes(StandardCharsets.US_ASCII));
    }

    @Test
    void uploadReturns201WithoutTheStoredFileName() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.upload(eq(userId), any())).thenReturn(resumeWithId(id));

        MvcResult result = mvc.perform(multipart("/api/v1/resumes").file(pdfFile())
                        .requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.parseStatus").value("pending"))
                .andExpect(jsonPath("$.confirmed").value(false))
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("0123456789abcdef").doesNotContain("fileRef");
    }

    @Test
    void aRejectedFileShowsTheServiceError() throws Exception {
        when(service.upload(eq(userId), any())).thenThrow(
                new ApiException(HttpStatus.valueOf(422), "scanned_pdf", "We couldn't find text in that PDF."));

        mvc.perform(multipart("/api/v1/resumes").file(pdfFile()).requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.error.code").value("scanned_pdf"));
    }

    @Test
    void aMissingFilePartReachesTheServiceAsNull() throws Exception {
        when(service.upload(eq(userId), isNull())).thenThrow(
                new ApiException(HttpStatus.BAD_REQUEST, "file_missing", "Choose a PDF to upload."));

        mvc.perform(multipart("/api/v1/resumes").requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("file_missing"));
    }

    @Test
    void currentReturnsTheResume() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.current(userId)).thenReturn(resumeWithId(id));

        mvc.perform(get("/api/v1/resumes/current").requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()));
    }

    @Test
    void currentIs404WhenThereIsNoResume() throws Exception {
        when(service.current(userId)).thenThrow(ApiException.notFound());

        mvc.perform(get("/api/v1/resumes/current").requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
    }

    @Test
    void deleteReturns204() throws Exception {
        UUID id = UUID.randomUUID();
        mvc.perform(delete("/api/v1/resumes/" + id).requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isNoContent());
        verify(service).delete(userId, id);
    }

    @Test
    void aMalformedIdLooksLikeAMissingOne() throws Exception {
        mvc.perform(delete("/api/v1/resumes/not-a-uuid").requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
    }
}