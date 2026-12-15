package com.mockmate.resume;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "claims")
public class Claim {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "resume_id", nullable = false, updatable = false)
    private UUID resumeId;

    @Column(nullable = false)
    private String text;

    @Column(nullable = false)
    private String kind;

    @Column(name = "project_name")
    private String projectName;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Claim() {} // for JPA

    public Claim(UUID resumeId, String text, String kind, String projectName, Instant createdAt) {
        this.resumeId = resumeId;
        this.text = text;
        this.kind = kind;
        this.projectName = projectName;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getResumeId() { return resumeId; }
    public String getText() { return text; }
    public String getKind() { return kind; }
    public String getProjectName() { return projectName; }

    /** Only used to keep the list order when a claim is kept on re-confirm. */
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}