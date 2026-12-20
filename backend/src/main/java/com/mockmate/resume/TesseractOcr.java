package com.mockmate.resume;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.mockmate.common.ApiException;

/**
 * Reads scanned resumes with the Tesseract program. The page pictures live in a temporary folder
 * that is always deleted, and the text is never logged. Only one scan is read at a time.
 */
@Component
public class TesseractOcr implements PdfOcr {
    private static final Logger log = LoggerFactory.getLogger(TesseractOcr.class);
    private static final float DPI = 250f;
    private static final float MAX_SIDE_PIXELS = 5000f;
    private static final long PAGE_TIMEOUT_SECONDS = 40;
    private static final long WAIT_FOR_TURN_SECONDS = 20;

    private final String command;
    private final Semaphore turn = new Semaphore(1);
    private volatile Boolean available;

    public TesseractOcr(@Value("${mockmate.resume.tesseract-command:tesseract}") String command) {
        this.command = command;
    }

    @Override
    public boolean isAvailable() {
        Boolean known = available;
        if (known == null) {
            known = probe();
            available = known;
        }
        return known;
    }

    @Override
    public String read(PDDocument document) {
        waitForTurn();
        Path dir = null;
        try {
            dir = Files.createTempDirectory("mm-ocr-");
            PDFRenderer renderer = new PDFRenderer(document);
            StringBuilder text = new StringBuilder();
            for (int page = 0; page < document.getNumberOfPages(); page++) {
                PDRectangle box = document.getPage(page).getMediaBox();
                float scale = DPI / 72f;
                if (box.getWidth() * scale > MAX_SIDE_PIXELS || box.getHeight() * scale > MAX_SIDE_PIXELS) {
                    continue; // a page this big is not a resume page
                }
                Path image = dir.resolve("page-" + page + ".png");
                BufferedImage picture = renderer.renderImageWithDPI(page, DPI, ImageType.GRAY);
                ImageIO.write(picture, "png", image.toFile());
                picture.flush();
                text.append(recognise(image, dir.resolve("page-" + page))).append('\n');
            }
            return text.toString();
        } catch (IOException | RuntimeException e) {
            log.warn("Reading a scan failed: {}", e.getClass().getSimpleName());
            return "";
        } finally {
            deleteQuietly(dir);
            turn.release();
        }
    }

    private String recognise(Path image, Path outBase) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(command, image.toString(), outBase.toString(), "-l", "eng");
        builder.environment().put("OMP_THREAD_LIMIT", "1");
        builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        builder.redirectError(ProcessBuilder.Redirect.DISCARD);
        Process process = builder.start();
        try {
            if (!process.waitFor(PAGE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return "";
            }
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            return "";
        }
        Path out = Path.of(outBase + ".txt");
        return Files.exists(out) ? Files.readString(out, StandardCharsets.UTF_8) : "";
    }

    private boolean probe() {
        try {
            ProcessBuilder builder = new ProcessBuilder(command, "--version");
            builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            builder.redirectError(ProcessBuilder.Redirect.DISCARD);
            Process process = builder.start();
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return false;
            }
            return process.exitValue() == 0;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void waitForTurn() {
        try {
            if (!turn.tryAcquire(WAIT_FOR_TURN_SECONDS, TimeUnit.SECONDS)) {
                throw busy();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw busy();
        }
    }

    private static ApiException busy() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ocr_busy",
                "Reading scans is busy right now. Try again in a minute, or type your details in by hand.");
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null) {
            return;
        }
        try (Stream<Path> files = Files.walk(dir)) {
            files.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // Nothing more to do for this file.
                }
            });
        } catch (IOException ignored) {
            // The folder is already gone.
        }
    }
}