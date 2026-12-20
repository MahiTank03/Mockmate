package com.mockmate.resume;

import java.io.IOException;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.mockmate.common.ApiException;

/**
 * Reads the text of a PDF. The PDF is never run. A page is drawn as a picture only for a scan,
 * and only when scan reading is switched on.
 */
@Component
public class PdfTextExtractor {
    private static final HttpStatus UNPROCESSABLE = HttpStatus.valueOf(422);

    public record Extracted(String text, int pages) {}

    private final int maxPages;
    private final int minTextChars;
    private final boolean ocrEnabled;
    private final PdfOcr ocr;

    /** Without scan reading. Existing tests use this one. */
    public PdfTextExtractor(int maxPages, int minTextChars) {
        this(maxPages, minTextChars, false, null);
    }

    /** Spring uses this one when the app starts. */
    @Autowired
    public PdfTextExtractor(@Value("${mockmate.resume.max-pages:6}") int maxPages,
                            @Value("${mockmate.resume.min-text-chars:80}") int minTextChars,
                            @Value("${mockmate.resume.ocr-enabled:false}") boolean ocrEnabled,
                            PdfOcr ocr) {
        this.maxPages = maxPages;
        this.minTextChars = minTextChars;
        this.ocrEnabled = ocrEnabled;
        this.ocr = ocr;
    }

    public Extracted extract(byte[] pdf) {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            int pages = document.getNumberOfPages();
            if (pages < 1) {
                throw unreadable();
            }
            if (pages > maxPages) {
                throw new ApiException(UNPROCESSABLE, "too_many_pages",
                        "That PDF has too many pages for a resume. Upload a shorter version.");
            }
            String text = new PDFTextStripper().getText(document).strip();
            if (visible(text) < minTextChars && ocrEnabled && ocr != null && ocr.isAvailable()) {
                text = ocr.read(document).strip();
                if (visible(text) < minTextChars) {
                    throw new ApiException(UNPROCESSABLE, "scanned_pdf",
                            "We couldn't read the text in that scan. Try a clearer scan or a text PDF, or type your details in by hand.");
                }
            }
            if (visible(text) < minTextChars) {
                throw new ApiException(UNPROCESSABLE, "scanned_pdf",
                        "We couldn't find text in that PDF. It looks like a scan. Export your resume as a text PDF and try again.");
            }
            return new Extracted(text, pages);
        } catch (ApiException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw unreadable();
        }
    }

    private static long visible(String text) {
        return text.chars().filter(c -> !Character.isWhitespace(c)).count();
    }

    private static ApiException unreadable() {
        return new ApiException(UNPROCESSABLE, "unreadable_pdf",
                "We couldn't read that PDF. Try exporting it again, or use a different file.");
    }
}