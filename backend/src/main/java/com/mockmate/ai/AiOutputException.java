package com.mockmate.ai;

/** The model answered, but not with something we can use. The message never contains resume or answer text. */
public class AiOutputException extends RuntimeException {
    public AiOutputException(String message) {
        super(message);
    }
}