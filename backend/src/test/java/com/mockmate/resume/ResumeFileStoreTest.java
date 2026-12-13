package com.mockmate.resume;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ResumeFileStoreTest {
    @TempDir
    Path temp;

    private ResumeFileStore store;

    @BeforeEach
    void setUp() {
        store = new ResumeFileStore(temp.resolve("store").toString());
    }

    @Test
    void savesTheBytesUnderARandomPdfName() throws Exception {
        byte[] data = "pdf bytes".getBytes(StandardCharsets.US_ASCII);
        String ref = store.save(data);
        assertThat(ref).matches("[0-9a-f]{32}\\.pdf");
        assertThat(Files.readAllBytes(temp.resolve("store").resolve(ref))).isEqualTo(data);
        assertThat(store.exists(ref)).isTrue();
    }

    @Test
    void everySaveGetsADifferentName() {
        byte[] data = "same bytes".getBytes(StandardCharsets.US_ASCII);
        assertThat(store.save(data)).isNotEqualTo(store.save(data));
    }

    @Test
    void deleteRemovesTheFile() {
        String ref = store.save("x".getBytes(StandardCharsets.US_ASCII));
        store.delete(ref);
        assertThat(store.exists(ref)).isFalse();
    }

    @Test
    void deleteIgnoresNamesThatAreNotOurs() throws Exception {
        Path outside = temp.resolve("secret.pdf");
        Files.writeString(outside, "keep me");
        store.save("x".getBytes(StandardCharsets.US_ASCII)); // makes sure the store folder exists

        store.delete("../secret.pdf");
        store.delete("secret.pdf");
        store.delete(null);

        assertThat(outside).exists();
    }
}