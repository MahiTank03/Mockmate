package com.mockmate.auth;

import java.util.UUID;

/** The caller, taken from a verified token. Never built from request data. */
public record AuthenticatedUser(UUID id, String role) {
}