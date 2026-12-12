package com.mockmate.common;

import org.springframework.http.HttpStatus;

/** Throw this for expected failures; the handler turns it into a safe response. */
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final String field;

    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, null);
    }

    public ApiException(HttpStatus status, String code, String message, String field) {
        super(message);
        this.status = status;
        this.code = code;
        this.field = field;
    }

    /** Foreign or missing ids both return 404 so existence is never leaked. */
    public static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "not_found", "We couldn't find that.");
    }

    public HttpStatus status() { return status; }
    public String code() { return code; }
    public String field() { return field; }
}