package com.mockmate.resume;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

class ResumeTextMaskerTest {
    private final ResumeTextMasker masker = new ResumeTextMasker();

    @Test
    void removesEmailsPhonesAndProfileLinks() {
        String text = "Contact: sample.student@example.com, +91 98765 43210, 9876543210, "
                + "https://github.com/sample/repo, www.sample.dev, linkedin.com/in/sample";
        String masked = masker.mask(text);

        assertThat(masked).doesNotContain("example.com").doesNotContain("98765").doesNotContain("9876543210")
                .doesNotContain("github").doesNotContain("sample.dev").doesNotContain("linkedin");
        assertThat(masked).contains("[email]").contains("[phone]").contains("[link]");
    }

    @Test
    void keepsEverythingThatIsNotContactDetails() {
        String text = "B.Tech 2023 - 2027, CGPA 8.5/10. Skills: Java, Spring Boot, MySQL. Built 3 projects in 2025.";
        assertThat(masker.mask(text)).isEqualTo(text);
    }

    @Test
    void handlesNullAndEmpty() {
        assertThat(masker.mask(null)).isEmpty();
        assertThat(masker.mask("")).isEmpty();
    }
}