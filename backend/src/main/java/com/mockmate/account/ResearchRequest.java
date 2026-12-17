package com.mockmate.account;

import jakarta.validation.constraints.NotNull;

public record ResearchRequest(@NotNull(message = "Choose on or off.") Boolean enabled) {
}