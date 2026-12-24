package com.fitraa.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "friendships")
public class FriendshipJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "requester_id", nullable = false)
    private UUID requesterId;

    @Column(name = "addressee_id", nullable = false)
    private UUID addresseeId;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "shared_streak_days", nullable = false)
    private int sharedStreakDays;

    @Column(name = "last_shared_streak_date")
    private LocalDate lastSharedStreakDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FriendshipJpaEntity() {
    }

    public FriendshipJpaEntity(
            UUID id,
            UUID requesterId,
            UUID addresseeId,
            String status,
            int sharedStreakDays,
            LocalDate lastSharedStreakDate,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.requesterId = requesterId;
        this.addresseeId = addresseeId;
        this.status = status;
        this.sharedStreakDays = sharedStreakDays;
        this.lastSharedStreakDate = lastSharedStreakDate;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getRequesterId() { return requesterId; }
    public UUID getAddresseeId() { return addresseeId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getSharedStreakDays() { return sharedStreakDays; }
    public void setSharedStreakDays(int sharedStreakDays) { this.sharedStreakDays = sharedStreakDays; }
    public LocalDate getLastSharedStreakDate() { return lastSharedStreakDate; }
    public void setLastSharedStreakDate(LocalDate lastSharedStreakDate) { this.lastSharedStreakDate = lastSharedStreakDate; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public UUID otherUserId(UUID me) {
        return requesterId.equals(me) ? addresseeId : requesterId;
    }
}
