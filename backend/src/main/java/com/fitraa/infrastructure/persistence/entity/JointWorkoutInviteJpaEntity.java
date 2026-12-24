package com.fitraa.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "joint_workout_invites")
public class JointWorkoutInviteJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "sender_id", nullable = false)
    private UUID senderId;

    @Column(name = "receiver_id", nullable = false)
    private UUID receiverId;

    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    @Column(name = "mode", nullable = false, length = 24)
    private String mode;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "workout_title", length = 160)
    private String workoutTitle;

    @Column(name = "note", length = 400)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    protected JointWorkoutInviteJpaEntity() {
    }

    public JointWorkoutInviteJpaEntity(
            UUID id,
            UUID senderId,
            UUID receiverId,
            LocalDate scheduledDate,
            String mode,
            String status,
            String workoutTitle,
            String note,
            Instant createdAt,
            Instant respondedAt
    ) {
        this.id = id;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.scheduledDate = scheduledDate;
        this.mode = mode;
        this.status = status;
        this.workoutTitle = workoutTitle;
        this.note = note;
        this.createdAt = createdAt;
        this.respondedAt = respondedAt;
    }

    public UUID getId() { return id; }
    public UUID getSenderId() { return senderId; }
    public UUID getReceiverId() { return receiverId; }
    public LocalDate getScheduledDate() { return scheduledDate; }
    public String getMode() { return mode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getWorkoutTitle() { return workoutTitle; }
    public void setWorkoutTitle(String workoutTitle) { this.workoutTitle = workoutTitle; }
    public String getNote() { return note; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getRespondedAt() { return respondedAt; }
    public void setRespondedAt(Instant respondedAt) { this.respondedAt = respondedAt; }
}
