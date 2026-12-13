package com.mockmate.resume;

import com.mockmate.common.ApiException;
import com.mockmate.support.TestPdfs;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PdfTextExtractorTest {
    private final PdfTextExtractor extractor = new PdfTextExtractor(6, 80);

    @Test
    void readsTheTextAndCountsThePages() {
        PdfTextExtractor.Extracted result = extractor.extract(TestPdfs.withText(2));
        assertThat(result.pages()).isEqualTo(2);
        assertThat(result.text()).contains("Online Shopping").contains("Spring Boot");
    }

    @Test
    void aPdfWithoutTextIsTreatedAsScanned() {
        ApiException e = assertThrows(ApiException.class, () -> extractor.extract(TestPdfs.blank(1)));
        assertThat(e.code()).isEqualTo("scanned_pdf");
        assertThat(e.status().value()).isEqualTo(422);
    }

    @Test
    void bytesThatAreNotARealPdfAreUnreadable() {
        byte[] junk = "%PDF-1.7 this is not really a pdf".getBytes(StandardCharsets.US_ASCII);
        ApiException e = assertThrows(ApiException.class, () -> extractor.extract(junk));
        assertThat(e.code()).isEqualTo("unreadable_pdf");
        assertThat(e.status().value()).isEqualTo(422);
    }

    @Test
    void tooManyPagesAreRejected() {
        PdfTextExtractor strict = new PdfTextExtractor(2, 80);
        ApiException e = assertThrows(ApiException.class, () -> strict.extract(TestPdfs.withText(3)));
        assertThat(e.code()).isEqualTo("too_many_pages");
    }
}