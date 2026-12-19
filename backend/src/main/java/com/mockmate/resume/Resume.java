package com.mockmate.resume;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Maps the resumes table from V1__init.sql. The parsed JSON columns are added in the next slice. */
@Entity
@Table(name = "resumes")
public class Resume {
    public static final String SOURCE_UPLOAD = "upload";
    /** Text was read from the PDF; the structured fields are not built yet. */
    public static final String STATUS_PENDING = "pending";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "file_ref")
    private String fileRef;

    @Column(nullable = false)
    private String source;

    @Column(name = "parse_status", nullable = false)
    private String parseStatus;

    @Column(nullable = false)
    private boolean confirmed;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Resume() {} // for JPA

    public static Resume uploaded(UUID userId, String fileRef, Instant now) {
        Resume r = new Resume();
        r.userId = userId;
        r.fileRef = fileRef;
        r.source = SOURCE_UPLOAD;
        r.parseStatus = STATUS_PENDING;
        r.confirmed = false;
        r.createdAt = now;
        return r;
    }

    /** A resume the student types in by hand, for example when the PDF is a scan. It has no file. */
    public static Resume manual(UUID userId, Instant now) {
        Resume r = new Resume();
        r.userId = userId;
        r.fileRef = null;
        r.source = "manual";
        r.parseStatus = STATUS_PENDING;
        r.confirmed = false;
        r.createdAt = now;
        return r;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getFileRef() { return fileRef; }
    public String getSource() { return source; }
    public String getParseStatus() { return parseStatus; }
    public boolean isConfirmed() { return confirmed; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public Instant getCreatedAt() { return createdAt; }
}