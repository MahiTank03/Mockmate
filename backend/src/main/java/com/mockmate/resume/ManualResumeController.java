package com.mockmate.resume;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;

@RestController
@RequestMapping("/api/v1/resumes")
public class ManualResumeController {
    private final ManualResumeService manual;

    public ManualResumeController(ManualResumeService manual) {
        this.manual = manual;
    }

    @PostMapping("/manual")
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeReviewService.View create(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller) {
        return manual.create(caller.id());
    }
}