package com.mockmate.resume;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.common.ApiException;

@RestController
@RequestMapping("/api/v1/resumes")
public class ResumeReviewController {
    private final ResumeReviewService review;

    public ResumeReviewController(ResumeReviewService review) {
        this.review = review;
    }

    @GetMapping("/current/review")
    public ResumeReviewService.View current(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller) {
        return review.current(caller.id());
    }

    @PostMapping("/{id}/parse")
    public ResumeReviewService.View parse(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                                          @PathVariable("id") String id) {
        return review.parse(caller.id(), parseId(id));
    }

    @PutMapping("/{id}")
    public ResumeReviewService.View confirm(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                                            @PathVariable("id") String id,
                                            @RequestBody ParsedResume body) {
        return review.confirm(caller.id(), parseId(id), body);
    }

    /** A malformed id looks exactly like a missing one. */
    private static UUID parseId(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            throw ApiException.notFound();
        }
    }
}