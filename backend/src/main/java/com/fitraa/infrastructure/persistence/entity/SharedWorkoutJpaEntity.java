package com.fitraa.infrastructure.persistence.entity;

import com.fitraa.domain.model.SharedSplitSnapshot;
import com.fitraa.domain.model.SplitType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "shared_workouts")
@Getter
@Setter
@NoArgsConstructor
public class SharedWorkoutJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "share_code", nullable = false, unique = true, length = 16)
    private String shareCode;

    @Column(name = "creator_user_id", nullable = false)
    private UUID creatorUserId;

    @Column(name = "source_split_id")
    private UUID sourceSplitId;

    @Column(name = "creator_display_name", nullable = false, length = 120)
    private String creatorDisplayName;

    @Column(name = "split_name", nullable = false, length = 120)
    private String splitName;

    @Enumerated(EnumType.STRING)
    @Column(name = "split_type", nullable = false, length = 30)
    private SplitType splitType;

    @Column(name = "days_per_week", nullable = false)
    private short daysPerWeek;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "split_snapshot", nullable = false, columnDefinition = "jsonb")
    private SharedSplitSnapshot splitSnapshot;

    @Column(name = "import_count", nullable = false)
    private int importCount;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
