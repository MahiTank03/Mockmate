package com.mockmate.study;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class AnonymizerTest {
    private final List<Anonymizer.Term> aarav =
            Anonymizer.termsFor("Aarav Rao", "aarav.rao@example.com", "Sample Institute of Technology", List.of());

    @Test
    void hidesEmailsLinksHandlesAndPhoneNumbers() {
        Anonymizer.Result r = Anonymizer.redact(
                "Mail me at aarav.rao@example.com or +91 98765 43210, see github.com/aarav/shop or @aarav_dev.", List.of());

        assertThat(r.text()).isEqualTo("Mail me at [email] or [phone], see [link] or [handle].");
        assertThat(r.replacements()).isEqualTo(4);
    }

    @Test
    void keepsShortNumbersThatAreNotPhoneNumbers() {
        Anonymizer.Result r = Anonymizer.redact("I built 3 services and 12 tables in 2025.", List.of());

        assertThat(r.text()).isEqualTo("I built 3 services and 12 tables in 2025.");
        assertThat(r.replacements()).isZero();
    }

    @Test
    void hidesTheNameInAnyCapitalisationAndEachPartOfIt() {
        Anonymizer.Result r = Anonymizer.redact("I am Aarav Rao. People call me aarav, and Rao for short.", aarav);

        assertThat(r.text()).isEqualTo("I am [name]. People call me [name], and [name] for short.");
    }

    @Test
    void doesNotHideAWordThatOnlyContainsTheName() {
        assertThat(Anonymizer.redact("Raoul and Aaravind are different people.", aarav).text())
                .isEqualTo("Raoul and Aaravind are different people.");
    }

    @Test
    void hidesTheCollegeButNotGenericWords() {
        Anonymizer.Result r = Anonymizer.redact(
                "I studied at Sample Institute of Technology. Technology is my passion.", aarav);

        assertThat(r.text()).isEqualTo("I studied at [college]. Technology is my passion.");
    }

    @Test
    void hidesExtraPrivateTermsFromTheResearcher() {
        List<Anonymizer.Term> terms = Anonymizer.termsFor("Aarav Rao", null, "", List.of("Acme Technologies", "Pune"));

        assertThat(Anonymizer.redact("My internship at Acme Technologies in Pune was great.", terms).text())
                .isEqualTo("My internship at [private] in [private] was great.");
    }

    @Test
    void handlesEmptyAndMissingText() {
        assertThat(Anonymizer.redact(null, aarav).text()).isEmpty();
        assertThat(Anonymizer.redact("", aarav).replacements()).isZero();
        assertThat(Anonymizer.termsFor(null, null, null, null)).isEmpty();
    }

    @Test
    void theEmailNameCountsAsAName() {
        List<Anonymizer.Term> terms = Anonymizer.termsFor(null, "nikunj361@example.com", null, null);

        assertThat(Anonymizer.redact("Call me nikunj361.", terms).text()).isEqualTo("Call me [name].");
    }
}