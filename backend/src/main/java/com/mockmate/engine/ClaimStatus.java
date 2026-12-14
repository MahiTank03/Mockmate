package com.mockmate.engine;

public enum ClaimStatus {
    UNTESTED, SUPPORTED, VAGUE, CONTRADICTED;

    /** The status after a newer result. */
    public ClaimStatus merge(ClaimStatus next) {
        if (this == CONTRADICTED || next == UNTESTED) {
            return this;
        }
        return next;
    }
}