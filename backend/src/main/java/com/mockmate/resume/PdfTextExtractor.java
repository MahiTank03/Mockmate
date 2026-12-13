package com.mockmate.resume;

import java.io.IOException;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.mockmate.common.ApiException;

/** Text extraction only. The PDF is never rendered or run. */
@Component
public class PdfTextExtractor {
    private static final HttpStatus UNPROCESSABLE = HttpStatus.valueOf(422);

    public record Extracted(String text, int pages) {}

    private final int maxPages;
    private final int minTextChars;

    public PdfTextExtractor(@Value("${mockmate.resume.max-pages:6}") int maxPages,
                            @Value("${mockmate.resume.min-text-chars:80}") int minTextChars) {
        this.maxPages = maxPages;
        this.minTextChars = minTextChars;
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
            long visible = text.chars().filter(c -> !Character.isWhitespace(c)).count();
            if (visible < minTextChars) {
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

    private static ApiException unreadable() {
        return new ApiException(UNPROCESSABLE, "unreadable_pdf",
                "We couldn't read that PDF. Try exporting it again, or use a different file.");
    }
}