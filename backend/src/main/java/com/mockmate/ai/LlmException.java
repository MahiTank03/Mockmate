package com.mockmate.ai;

/** The model could not be reached, was too slow, or answered with an error. Never contains resume or answer text. */
public class LlmException extends RuntimeException {
    public LlmException(String message) {
        super(message);
    }

    public LlmException(String message, Throwable cause) {
        super(message, cause);
    }
}