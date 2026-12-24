package com.fitraa.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "workout_posts")
public class WorkoutPostJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "training_log_id")
    private UUID trainingLogId;

    @Column(name = "post_type", nullable = false, length = 16)
    private String postType;

    @Column(name = "media_object_key", nullable = false, length = 255)
    private String mediaObjectKey;

    @Column(name = "caption", length = 280)
    private String caption;

    @Column(name = "workout_title", length = 160)
    private String workoutTitle;

    @Column(name = "streak_days", nullable = false)
    private int streakDays;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected WorkoutPostJpaEntity() {
    }

    public WorkoutPostJpaEntity(
            UUID id,
            UUID userId,
            UUID trainingLogId,
            String postType,
            String mediaObjectKey,
            String caption,
            String workoutTitle,
            int streakDays,
            Instant expiresAt,
            Instant createdAt
    ) {
        this.id = id;
        this.userId = userId;
        this.trainingLogId = trainingLogId;
        this.postType = postType;
        this.mediaObjectKey = mediaObjectKey;
        this.caption = caption;
        this.workoutTitle = workoutTitle;
        this.streakDays = streakDays;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getTrainingLogId() { return trainingLogId; }
    public String getPostType() { return postType; }
    public String getMediaObjectKey() { return mediaObjectKey; }
    public String getCaption() { return caption; }
    public String getWorkoutTitle() { return workoutTitle; }
    public int getStreakDays() { return streakDays; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
}
