package com.mockmate.profile;

import jakarta.validation.constraints.AssertTrue;

public record ConsentRequest(
        @AssertTrue(message = "You need to agree before you can upload a resume.")
        boolean aiProcessing,

        boolean researchConsent) {
}