package com.fitraa.infrastructure.persistence.entity;

import com.fitraa.domain.model.AccentColor;
import com.fitraa.domain.model.ActivityLevel;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.SoundProfile;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.ThemeMode;
import com.fitraa.domain.model.ThemePreset;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.WeightUnit;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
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
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class UserJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "email", nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "weight_kg", precision = 5, scale = 2)
    private BigDecimal weightKg;

    @Column(name = "height_cm", precision = 5, scale = 2)
    private BigDecimal heightCm;

    @Column(name = "age")
    private Short age;

    @Enumerated(EnumType.STRING)
    @Column(name = "sex", length = 20)
    private Sex sex;

    @Enumerated(EnumType.STRING)
    @Column(name = "fitness_level", length = 20)
    private FitnessLevel fitnessLevel;

    @Column(name = "session_duration_minutes")
    private Short sessionDurationMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "weight_unit", nullable = false, length = 5)
    private WeightUnit weightUnit;

    @Column(name = "sound_enabled", nullable = false)
    private boolean soundEnabled;

    @Enumerated(EnumType.STRING)
    @Column(name = "sound_profile", nullable = false, length = 32)
    private SoundProfile soundProfile = SoundProfile.TACTICAL_BEEP;

    @Enumerated(EnumType.STRING)
    @Column(name = "accent_color", nullable = false, length = 20)
    private AccentColor accentColor = AccentColor.CRIMSON;

    @Enumerated(EnumType.STRING)
    @Column(name = "theme_mode", nullable = false, length = 10)
    private ThemeMode themeMode = ThemeMode.DARK;

    @Enumerated(EnumType.STRING)
    @Column(name = "theme_preset", nullable = false, length = 32)
    private ThemePreset themePreset = ThemePreset.DEFAULT;

    @Column(name = "avatar_object_key", length = 255)
    private String avatarObjectKey;

    @Column(name = "language", nullable = false, length = 10)
    private String language = "pt-BR";

    @Column(name = "onboarding_completed", nullable = false)
    private boolean onboardingCompleted;

    @Enumerated(EnumType.STRING)
    @Column(name = "primary_goal", length = 40)
    private TrainingGoal primaryGoal;

    @Column(name = "training_experience_months")
    private Short trainingExperienceMonths;

    @Column(name = "days_per_week_available")
    private Short daysPerWeekAvailable;

    @Enumerated(EnumType.STRING)
    @Column(name = "equipment_access", length = 30)
    private EquipmentAccess equipmentAccess;

    @Column(name = "sleep_hours_avg", precision = 3, scale = 1)
    private BigDecimal sleepHoursAvg;

    @Enumerated(EnumType.STRING)
    @Column(name = "stress_level", length = 20)
    private StressLevel stressLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "recovery_capacity", length = 20)
    private RecoveryCapacity recoveryCapacity;

    @Column(name = "body_fat_percentage", precision = 4, scale = 1)
    private BigDecimal bodyFatPercentage;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_level", length = 30)
    private ActivityLevel activityLevel;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "injuries_limitations", nullable = false, columnDefinition = "jsonb")
    private List<String> injuriesLimitations = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "priority_muscle_groups", nullable = false, columnDefinition = "jsonb")
    private List<String> priorityMuscleGroups = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "missing_gym_equipment", nullable = false, columnDefinition = "jsonb")
    private List<String> missingGymEquipment = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "home_equipment", nullable = false, columnDefinition = "jsonb")
    private List<String> homeEquipment = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "practiced_sports", nullable = false, columnDefinition = "jsonb")
    private List<String> practicedSports = new ArrayList<>();

    @Column(name = "sport_focus", length = 40)
    private String sportFocus;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_split_type", length = 30)
    private SplitType preferredSplitType;

    @Column(name = "lgpd_consent_accepted_at")
    private Instant lgpdConsentAcceptedAt;

    @Column(name = "lgpd_consent_version", length = 24)
    private String lgpdConsentVersion;

    @Column(name = "health_data_consent_accepted_at")
    private Instant healthDataConsentAcceptedAt;

    @Column(name = "friend_code", unique = true, length = 16)
    private String friendCode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
