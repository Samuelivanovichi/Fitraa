package com.fitraa.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "social_moderation_tickets")
public class SocialModerationTicketJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "reporter_user_id", nullable = false)
    private UUID reporterUserId;

    @Column(name = "reported_user_id", nullable = false)
    private UUID reportedUserId;

    @Column(name = "post_id")
    private UUID postId;

    @Column(name = "post_type", nullable = false, length = 16)
    private String postType;

    @Column(name = "reason_category", nullable = false, length = 40)
    private String reasonCategory;

    @Column(name = "ticket_content", nullable = false, length = 1000)
    private String ticketContent;

    @Column(name = "post_caption", length = 280)
    private String postCaption;

    @Column(name = "evidence_media_object_key", nullable = false, length = 255)
    private String evidenceMediaObjectKey;

    @Column(name = "hide_for_reporter", nullable = false)
    private boolean hideForReporter;

    @Column(name = "status", nullable = false, length = 24)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SocialModerationTicketJpaEntity() {
    }

    public SocialModerationTicketJpaEntity(
            UUID id,
            UUID reporterUserId,
            UUID reportedUserId,
            UUID postId,
            String postType,
            String reasonCategory,
            String ticketContent,
            String postCaption,
            String evidenceMediaObjectKey,
            boolean hideForReporter,
            String status,
            Instant createdAt
    ) {
        this.id = id;
        this.reporterUserId = reporterUserId;
        this.reportedUserId = reportedUserId;
        this.postId = postId;
        this.postType = postType;
        this.reasonCategory = reasonCategory;
        this.ticketContent = ticketContent;
        this.postCaption = postCaption;
        this.evidenceMediaObjectKey = evidenceMediaObjectKey;
        this.hideForReporter = hideForReporter;
        this.status = status;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getReporterUserId() { return reporterUserId; }
    public UUID getReportedUserId() { return reportedUserId; }
    public UUID getPostId() { return postId; }
    public String getPostType() { return postType; }
    public String getReasonCategory() { return reasonCategory; }
    public String getTicketContent() { return ticketContent; }
    public String getPostCaption() { return postCaption; }
    public String getEvidenceMediaObjectKey() { return evidenceMediaObjectKey; }
    public boolean isHideForReporter() { return hideForReporter; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
