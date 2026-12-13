package com.mockmate.resume;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.common.ApiException;

@RestController
@RequestMapping("/api/v1/resumes")
public class ResumeController {
    private final ResumeService resumes;

    public ResumeController(ResumeService resumes) {
        this.resumes = resumes;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeResponse upload(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                                 @RequestParam(value = "file", required = false) MultipartFile file) {
        return ResumeResponse.from(resumes.upload(caller.id(), file));
    }

    @GetMapping("/current")
    public ResumeResponse current(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller) {
        return ResumeResponse.from(resumes.current(caller.id()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                       @PathVariable("id") String id) {
        resumes.delete(caller.id(), parse(id));
    }

    /** A malformed id looks exactly like a missing one. */
    private static UUID parse(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            throw ApiException.notFound();
        }
    }
}