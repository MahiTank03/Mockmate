package com.mockmate.meta;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public, cheap endpoint. The frontend pings it to warm a cold-started host. */
@RestController
public class MetaController {
    private final String version;

    public MetaController(@Value("${mockmate.version}") String version) {
        this.version = version;
    }

    @GetMapping("/api/v1/meta")
    public Meta meta() {
        return new Meta("mockmate", version);
    }

    public record Meta(String name, String version) {}
}
