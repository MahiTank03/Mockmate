package com.mockmate.resume;

import java.util.UUID;

public record ResumeResponse(UUID id, String parseStatus, boolean confirmed) {

    public static ResumeResponse from(Resume r) {
        return new ResumeResponse(r.getId(), r.getParseStatus(), r.isConfirmed());
    }
}