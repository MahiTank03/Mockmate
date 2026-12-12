package com.mockmate.common;

/**
 * Every error leaves the API as { "error": { "code", "message", "field" } }.
 * "field" names the form input the error belongs to, or is null.
 */
public record ApiError(Body error) {
    public record Body(String code, String message, String field) {}

    public static ApiError of(String code, String message) {
        return new ApiError(new Body(code, message, null));
    }

    public static ApiError of(String code, String message, String field) {
        return new ApiError(new Body(code, message, field));
    }
}