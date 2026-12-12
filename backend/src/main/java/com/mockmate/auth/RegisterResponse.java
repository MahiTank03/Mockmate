package com.mockmate.auth;

import java.util.UUID;

public record RegisterResponse(UUID id, String email) {}