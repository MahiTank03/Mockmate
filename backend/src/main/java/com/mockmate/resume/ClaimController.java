package com.mockmate.resume;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.common.ApiException;

@RestController
@RequestMapping("/api/v1")
public class ClaimController {
    public record View(UUID id, String text, String kind, String projectName) {}

    private final ClaimService service;

    public ClaimController(ClaimService service) {
        this.service = service;
    }

    @GetMapping("/resumes/{id}/claims")
    public List<View> list(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                           @PathVariable("id") String id) {
        return views(service.list(caller.id(), parse(id)));
    }

    @PostMapping("/resumes/{id}/claims")
    public List<View> generate(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                               @PathVariable("id") String id) {
        return views(service.generate(caller.id(), parse(id)));
    }

    @DeleteMapping("/claims/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                       @PathVariable("id") String id) {
        service.delete(caller.id(), parse(id));
    }

    private static List<View> views(List<Claim> claims) {
        return claims.stream()
                .map(c -> new View(c.getId(), c.getText(), c.getKind(), c.getProjectName()))
                .toList();
    }

    private static UUID parse(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            throw ApiException.notFound();
        }
    }
}