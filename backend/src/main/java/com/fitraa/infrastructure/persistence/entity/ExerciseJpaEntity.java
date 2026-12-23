package com.fitraa.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "exercises")
@Getter
@Setter
@NoArgsConstructor
public class ExerciseJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "external_id", nullable = false, unique = true, length = 100)
    private String externalId;

    @Column(name = "name_en", nullable = false, length = 200)
    private String nameEn;

    @Column(name = "name_pt", nullable = false, length = 200)
    private String namePt;

    @Column(name = "name_es", nullable = false, length = 200)
    private String nameEs = "";

    @Column(name = "body_part", nullable = false, length = 80)
    private String bodyPart;

    @Column(name = "target_muscle", nullable = false, length = 80)
    private String targetMuscle;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "secondary_muscles", nullable = false, columnDefinition = "jsonb")
    private List<String> secondaryMuscles = new ArrayList<>();

    @Column(name = "equipment", nullable = false, length = 80)
    private String equipment;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "instructions_pt", nullable = false, columnDefinition = "jsonb")
    private List<String> instructionsPt = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "instructions_en", nullable = false, columnDefinition = "jsonb")
    private List<String> instructionsEn = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "instructions_es", nullable = false, columnDefinition = "jsonb")
    private List<String> instructionsEs = new ArrayList<>();

    @Column(name = "explanation_pt", nullable = false, columnDefinition = "TEXT")
    private String explanationPt;

    @Column(name = "explanation_en", nullable = false, columnDefinition = "TEXT")
    private String explanationEn = "";

    @Column(name = "explanation_es", nullable = false, columnDefinition = "TEXT")
    private String explanationEs = "";

    @Column(name = "purpose_pt", nullable = false, columnDefinition = "TEXT")
    private String purposePt;

    @Column(name = "purpose_en", nullable = false, columnDefinition = "TEXT")
    private String purposeEn = "";

    @Column(name = "purpose_es", nullable = false, columnDefinition = "TEXT")
    private String purposeEs = "";

    @Column(name = "media_object_key", length = 512)
    private String mediaObjectKey;

    @Column(name = "media_content_type", length = 100)
    private String mediaContentType;

    @Column(name = "source_media_url", length = 1024)
    private String sourceMediaUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
