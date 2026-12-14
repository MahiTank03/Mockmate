package com.mockmate.resume;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Private storage for resume PDFs. Files get random names and are never served by a public URL. */
@Component
public class ResumeFileStore {
    private static final Pattern REF = Pattern.compile("[0-9a-f]{32}\\.pdf");

    private final Path dir;

    public ResumeFileStore(@Value("${mockmate.resume.storage-dir:/data/resumes}") String dir) {
        this.dir = Path.of(dir).toAbsolutePath().normalize();
    }

    /** Saves the bytes under a new random name and returns that name. */
    public String save(byte[] bytes) {
        String ref = UUID.randomUUID().toString().replace("-", "") + ".pdf";
        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve(ref), bytes, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store the resume file", e);
        }
        return ref;
    }

    /** Reads a stored file. A name that does not look like one of ours is refused. */
    public byte[] read(String ref) {
        if (!isValid(ref)) {
            throw new IllegalArgumentException("Not a stored resume file name");
        }
        try {
            return Files.readAllBytes(dir.resolve(ref));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the resume file", e);
        }
    }

    /** Deletes a stored file. A name that does not look like one of ours is ignored, so nothing outside the folder can be touched. */
    public void delete(String ref) {
        if (!isValid(ref)) {
            return;
        }
        try {
            Files.deleteIfExists(dir.resolve(ref));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not delete the resume file", e);
        }
    }

    public boolean exists(String ref) {
        return isValid(ref) && Files.exists(dir.resolve(ref));
    }

    private static boolean isValid(String ref) {
        return ref != null && REF.matcher(ref).matches();
    }
}