package com.mockmate.resume;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import com.mockmate.common.ApiException;

class PdfTextExtractorOcrTest {
    private static final String LONG_TEXT =
            "Built a REST API with Spring Boot and PostgreSQL for an online shop and wrote tests for the login and order flows";

    private static class FakeOcr implements PdfOcr {
        private final boolean available;
        private final String answer;
        int calls;

        FakeOcr(boolean available, String answer) {
            this.available = available;
            this.answer = answer;
        }

        @Override
        public boolean isAvailable() {
            return available;
        }

        @Override
        public String read(PDDocument document) {
            calls++;
            return answer;
        }
    }

    private static byte[] blankPdf() throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage());
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] textPdf() throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 10);
                content.newLineAtOffset(40, 700);
                content.showText(LONG_TEXT);
                content.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void readsAScanWhenScanReadingIsOn() throws IOException {
        FakeOcr ocr = new FakeOcr(true, LONG_TEXT);
        PdfTextExtractor extractor = new PdfTextExtractor(6, 80, true, ocr);

        PdfTextExtractor.Extracted result = extractor.extract(blankPdf());

        assertThat(result.text()).contains("REST API");
        assertThat(ocr.calls).isEqualTo(1);
    }

    @Test
    void keepsTheTextLayerAndSkipsScanReading() throws IOException {
        FakeOcr ocr = new FakeOcr(true, "should not be used");
        PdfTextExtractor extractor = new PdfTextExtractor(6, 80, true, ocr);

        PdfTextExtractor.Extracted result = extractor.extract(textPdf());

        assertThat(result.text()).contains("Spring Boot");
        assertThat(ocr.calls).isZero();
    }

    @Test
    void refusesAScanWhenNothingCanBeRead() throws IOException {
        PdfTextExtractor extractor = new PdfTextExtractor(6, 80, true, new FakeOcr(true, ""));
        byte[] scan = blankPdf();

        assertThatThrownBy(() -> extractor.extract(scan))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("couldn't read the text in that scan");
    }

    @Test
    void refusesAScanWhenScanReadingIsOff() throws IOException {
        PdfTextExtractor extractor = new PdfTextExtractor(6, 80);
        byte[] scan = blankPdf();

        assertThatThrownBy(() -> extractor.extract(scan))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("looks like a scan");
    }

    @Test
    void refusesAScanWhenTheReaderIsNotInstalled() throws IOException {
        FakeOcr ocr = new FakeOcr(false, LONG_TEXT);
        PdfTextExtractor extractor = new PdfTextExtractor(6, 80, true, ocr);
        byte[] scan = blankPdf();

        assertThatThrownBy(() -> extractor.extract(scan))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("looks like a scan");
        assertThat(ocr.calls).isZero();
    }
}