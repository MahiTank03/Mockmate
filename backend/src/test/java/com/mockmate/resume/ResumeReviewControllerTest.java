package com.mockmate.resume;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.common.ApiException;
import com.mockmate.resume.ParsedResume.Education;
import com.mockmate.resume.ParsedResume.Project;

@WebMvcTest(ResumeReviewController.class)
class ResumeReviewControllerTest {
    private static final String BODY = """
            {"education":{"college":"Sample Engineering College","degree":"B.Tech","graduationYear":2027},
             "skills":["Java"],
             "projects":[{"name":"Online Shopping","description":"A store.","technologies":["Java"]}],
             "experience":["Summer intern"],
             "lowConfidence":[]}""";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ResumeReviewService service;

    private final UUID userId = UUID.randomUUID();
    private final UUID resumeId = UUID.randomUUID();

    private AuthenticatedUser caller() {
        return new AuthenticatedUser(userId, "student");
    }

    private ResumeReviewService.View view(boolean confirmed) {
        ParsedResume data = new ParsedResume(new Education("Sample Engineering College", "B.Tech", 2027), List.of("Java"),
                List.of(new Project("Online Shopping", "A store.", List.of("Java"))), List.of("Summer intern"), List.of("projects"));
        return new ResumeReviewService.View(resumeId, "parsed", confirmed, data);
    }

    @Test
    void currentReturnsTheReviewData() throws Exception {
        when(service.current(userId)).thenReturn(view(false));

        mvc.perform(get("/api/v1/resumes/current/review").requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(resumeId.toString()))
                .andExpect(jsonPath("$.parseStatus").value("parsed"))
                .andExpect(jsonPath("$.confirmed").value(false))
                .andExpect(jsonPath("$.data.education.college").value("Sample Engineering College"))
                .andExpect(jsonPath("$.data.education.graduationYear").value(2027))
                .andExpect(jsonPath("$.data.skills[0]").value("Java"))
                .andExpect(jsonPath("$.data.projects[0].name").value("Online Shopping"))
                .andExpect(jsonPath("$.data.lowConfidence[0]").value("projects"));
    }

    @Test
    void currentIs404WhenThereIsNoResume() throws Exception {
        when(service.current(userId)).thenThrow(ApiException.notFound());
        mvc.perform(get("/api/v1/resumes/current/review").requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
    }

    @Test
    void parseReturnsTheResult() throws Exception {
        when(service.parse(userId, resumeId)).thenReturn(view(false));
        mvc.perform(post("/api/v1/resumes/" + resumeId + "/parse").requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parseStatus").value("parsed"));
    }

    @Test
    void aMalformedIdLooksLikeAMissingOne() throws Exception {
        mvc.perform(post("/api/v1/resumes/not-a-uuid/parse").requestAttr(AuthFilter.USER_ATTR, caller()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
        mvc.perform(put("/api/v1/resumes/not-a-uuid").requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void confirmPassesTheSubmittedResumeToTheService() throws Exception {
        when(service.confirm(eq(userId), eq(resumeId), any(ParsedResume.class))).thenReturn(view(true));

        mvc.perform(put("/api/v1/resumes/" + resumeId).requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmed").value(true));

        ArgumentCaptor<ParsedResume> sent = ArgumentCaptor.forClass(ParsedResume.class);
        verify(service).confirm(eq(userId), eq(resumeId), sent.capture());
        assertThat(sent.getValue().education().college()).isEqualTo("Sample Engineering College");
        assertThat(sent.getValue().education().graduationYear()).isEqualTo(2027);
        assertThat(sent.getValue().skills()).containsExactly("Java");
        assertThat(sent.getValue().projects().get(0).technologies()).containsExactly("Java");
    }

    @Test
    void aValidationErrorShowsTheFieldAndMessage() throws Exception {
        when(service.confirm(eq(userId), eq(resumeId), any(ParsedResume.class))).thenThrow(
                new ApiException(HttpStatus.BAD_REQUEST, "validation_error", "Add at least one skill.", "skills"));

        mvc.perform(put("/api/v1/resumes/" + resumeId).requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.field").value("skills"))
                .andExpect(jsonPath("$.error.message").value("Add at least one skill."));
    }

    @Test
    void aMissingBodyIsABadRequest() throws Exception {
        mvc.perform(put("/api/v1/resumes/" + resumeId).requestAttr(AuthFilter.USER_ATTR, caller())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("bad_request"));
    }
}   