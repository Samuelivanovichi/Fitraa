package com.fitraa.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class User {

    private final UUID id;
    private final String email;
    private String passwordHash;
    private String fullName;
    private BigDecimal weightKg;
    private BigDecimal heightCm;
    private Integer age;
    private Sex sex;
    private FitnessLevel fitnessLevel;
    private Integer sessionDurationMinutes;
    private WeightUnit weightUnit;
    private boolean soundEnabled;
    private SoundProfile soundProfile;
    private AccentColor accentColor;
    private ThemeMode themeMode;
    private ThemePreset themePreset;
    private String avatarObjectKey;
    private String language;
    private boolean onboardingCompleted;
    private TrainingGoal primaryGoal;
    private Integer trainingExperienceMonths;
    private Integer daysPerWeekAvailable;
    private EquipmentAccess equipmentAccess;
    private BigDecimal sleepHoursAvg;
    private StressLevel stressLevel;
    private RecoveryCapacity recoveryCapacity;
    private BigDecimal bodyFatPercentage;
    private ActivityLevel activityLevel;
    private List<String> injuriesLimitations;
    private List<String> priorityMuscleGroups;
    private List<String> missingGymEquipment = List.of();
    private List<String> homeEquipment = List.of();
    private List<String> practicedSports = List.of();
    private String sportFocus;
    private SplitType preferredSplitType;
    private Instant lgpdConsentAcceptedAt;
    private String lgpdConsentVersion;
    private Instant healthDataConsentAcceptedAt;
    private String friendCode;
    private final Instant createdAt;
    private Instant updatedAt;

    public User(
            UUID id,
            String email,
            String passwordHash,
            String fullName,
            BigDecimal weightKg,
            BigDecimal heightCm,
            Integer age,
            Sex sex,
            FitnessLevel fitnessLevel,
            Integer sessionDurationMinutes,
            WeightUnit weightUnit,
            boolean soundEnabled,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id,
                email,
                passwordHash,
                fullName,
                weightKg,
                heightCm,
                age,
                sex,
                fitnessLevel,
                sessionDurationMinutes,
                weightUnit,
                soundEnabled,
                SoundProfile.TACTICAL_BEEP,
                AccentColor.CRIMSON,
                ThemeMode.DARK,
                ThemePreset.DEFAULT,
                null,
                AppLanguage.PT_BR.code(),
                false,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                List.of(),
                null,
                createdAt,
                updatedAt
        );
    }

    public User(
            UUID id,
            String email,
            String passwordHash,
            String fullName,
            BigDecimal weightKg,
            BigDecimal heightCm,
            Integer age,
            Sex sex,
            FitnessLevel fitnessLevel,
            Integer sessionDurationMinutes,
            WeightUnit weightUnit,
            boolean soundEnabled,
            boolean onboardingCompleted,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            Integer daysPerWeekAvailable,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            BigDecimal bodyFatPercentage,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            SplitType preferredSplitType,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id,
                email,
                passwordHash,
                fullName,
                weightKg,
                heightCm,
                age,
                sex,
                fitnessLevel,
                sessionDurationMinutes,
                weightUnit,
                soundEnabled,
                SoundProfile.TACTICAL_BEEP,
                AccentColor.CRIMSON,
                ThemeMode.DARK,
                ThemePreset.DEFAULT,
                null,
                AppLanguage.PT_BR.code(),
                onboardingCompleted,
                primaryGoal,
                trainingExperienceMonths,
                daysPerWeekAvailable,
                equipmentAccess,
                sleepHoursAvg,
                stressLevel,
                recoveryCapacity,
                bodyFatPercentage,
                activityLevel,
                injuriesLimitations,
                priorityMuscleGroups,
                preferredSplitType,
                createdAt,
                updatedAt
        );
    }

    public User(
            UUID id,
            String email,
            String passwordHash,
            String fullName,
            BigDecimal weightKg,
            BigDecimal heightCm,
            Integer age,
            Sex sex,
            FitnessLevel fitnessLevel,
            Integer sessionDurationMinutes,
            WeightUnit weightUnit,
            boolean soundEnabled,
            String language,
            boolean onboardingCompleted,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            Integer daysPerWeekAvailable,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            BigDecimal bodyFatPercentage,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            SplitType preferredSplitType,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id,
                email,
                passwordHash,
                fullName,
                weightKg,
                heightCm,
                age,
                sex,
                fitnessLevel,
                sessionDurationMinutes,
                weightUnit,
                soundEnabled,
                SoundProfile.TACTICAL_BEEP,
                AccentColor.CRIMSON,
                ThemeMode.DARK,
                ThemePreset.DEFAULT,
                null,
                language,
                onboardingCompleted,
                primaryGoal,
                trainingExperienceMonths,
                daysPerWeekAvailable,
                equipmentAccess,
                sleepHoursAvg,
                stressLevel,
                recoveryCapacity,
                bodyFatPercentage,
                activityLevel,
                injuriesLimitations,
                priorityMuscleGroups,
                preferredSplitType,
                createdAt,
                updatedAt
        );
    }

    public User(
            UUID id,
            String email,
            String passwordHash,
            String fullName,
            BigDecimal weightKg,
            BigDecimal heightCm,
            Integer age,
            Sex sex,
            FitnessLevel fitnessLevel,
            Integer sessionDurationMinutes,
            WeightUnit weightUnit,
            boolean soundEnabled,
            SoundProfile soundProfile,
            AccentColor accentColor,
            ThemeMode themeMode,
            String language,
            boolean onboardingCompleted,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            Integer daysPerWeekAvailable,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            BigDecimal bodyFatPercentage,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            SplitType preferredSplitType,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id,
                email,
                passwordHash,
                fullName,
                weightKg,
                heightCm,
                age,
                sex,
                fitnessLevel,
                sessionDurationMinutes,
                weightUnit,
                soundEnabled,
                soundProfile,
                accentColor,
                themeMode,
                ThemePreset.DEFAULT,
                null,
                language,
                onboardingCompleted,
                primaryGoal,
                trainingExperienceMonths,
                daysPerWeekAvailable,
                equipmentAccess,
                sleepHoursAvg,
                stressLevel,
                recoveryCapacity,
                bodyFatPercentage,
                activityLevel,
                injuriesLimitations,
                priorityMuscleGroups,
                preferredSplitType,
                createdAt,
                updatedAt
        );
    }

    public User(
            UUID id,
            String email,
            String passwordHash,
            String fullName,
            BigDecimal weightKg,
            BigDecimal heightCm,
            Integer age,
            Sex sex,
            FitnessLevel fitnessLevel,
            Integer sessionDurationMinutes,
            WeightUnit weightUnit,
            boolean soundEnabled,
            SoundProfile soundProfile,
            AccentColor accentColor,
            ThemeMode themeMode,
            ThemePreset themePreset,
            String avatarObjectKey,
            String language,
            boolean onboardingCompleted,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            Integer daysPerWeekAvailable,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            BigDecimal bodyFatPercentage,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            SplitType preferredSplitType,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.email = normalizeEmail(email);
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash must not be null");
        this.fullName = normalizeFullName(fullName);
        this.weightKg = weightKg;
        this.heightCm = heightCm;
        this.age = age;
        this.sex = sex;
        this.fitnessLevel = fitnessLevel;
        this.sessionDurationMinutes = sessionDurationMinutes;
        this.weightUnit = weightUnit != null ? weightUnit : WeightUnit.KG;
        this.soundEnabled = soundEnabled;
        this.soundProfile = soundProfile != null ? soundProfile : SoundProfile.TACTICAL_BEEP;
        this.accentColor = accentColor != null ? accentColor : AccentColor.CRIMSON;
        this.themeMode = themeMode != null ? themeMode : ThemeMode.DARK;
        this.themePreset = themePreset != null ? themePreset : ThemePreset.DEFAULT;
        this.avatarObjectKey = (avatarObjectKey != null && !avatarObjectKey.isBlank()) ? avatarObjectKey.trim() : null;
        this.language = AppLanguage.normalizeCodeOrDefault(language);
        this.onboardingCompleted = onboardingCompleted;
        this.primaryGoal = primaryGoal;
        this.trainingExperienceMonths = trainingExperienceMonths;
        this.daysPerWeekAvailable = daysPerWeekAvailable;
        this.equipmentAccess = equipmentAccess;
        this.sleepHoursAvg = sleepHoursAvg;
        this.stressLevel = stressLevel;
        this.recoveryCapacity = recoveryCapacity;
        this.bodyFatPercentage = bodyFatPercentage;
        this.activityLevel = activityLevel;
        this.injuriesLimitations = sanitizeStringList(injuriesLimitations);
        this.priorityMuscleGroups = sanitizeStringList(priorityMuscleGroups);
        this.preferredSplitType = preferredSplitType;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static User registerNew(String email, String passwordHash, String fullName, Instant now) {
        return new User(
                UUID.randomUUID(),
                email,
                passwordHash,
                fullName,
                null,
                null,
                null,
                null,
                null,
                null,
                WeightUnit.KG,
                true,
                SoundProfile.TACTICAL_BEEP,
                AccentColor.CRIMSON,
                ThemeMode.DARK,
                ThemePreset.DEFAULT,
                null,
                AppLanguage.PT_BR.code(),
                false,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                List.of(),
                null,
                now,
                now
        );
    }

    public static String normalizeEmail(String rawEmail) {
        if (rawEmail == null) {
            throw new IllegalArgumentException("Email must not be null");
        }
        return rawEmail.trim().toLowerCase(Locale.ROOT);
    }

    public static String normalizeFullName(String rawName) {
        if (rawName == null) {
            throw new IllegalArgumentException("Full name must not be null");
        }
        return rawName.trim();
    }

    public void updateProfile(
            String fullName,
            BigDecimal weightKg,
            BigDecimal heightCm,
            Integer age,
            Sex sex,
            FitnessLevel fitnessLevel,
            Integer sessionDurationMinutes,
            WeightUnit weightUnit,
            Boolean soundEnabled,
            Instant now
    ) {
        updateProfile(
                fullName,
                weightKg,
                heightCm,
                age,
                sex,
                fitnessLevel,
                sessionDurationMinutes,
                weightUnit,
                soundEnabled,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                now
        );
    }

    public void updateProfile(
            String fullName,
            BigDecimal weightKg,
            BigDecimal heightCm,
            Integer age,
            Sex sex,
            FitnessLevel fitnessLevel,
            Integer sessionDurationMinutes,
            WeightUnit weightUnit,
            Boolean soundEnabled,
            Boolean onboardingCompleted,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            Integer daysPerWeekAvailable,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            BigDecimal bodyFatPercentage,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            SplitType preferredSplitType,
            Instant now
    ) {
        updateProfile(
                fullName,
                weightKg,
                heightCm,
                age,
                sex,
                fitnessLevel,
                sessionDurationMinutes,
                weightUnit,
                soundEnabled,
                null,
                onboardingCompleted,
                primaryGoal,
                trainingExperienceMonths,
                daysPerWeekAvailable,
                equipmentAccess,
                sleepHoursAvg,
                stressLevel,
                recoveryCapacity,
                bodyFatPercentage,
                activityLevel,
                injuriesLimitations,
                priorityMuscleGroups,
                preferredSplitType,
                now
        );
    }

    public void updateProfile(
            String fullName,
            BigDecimal weightKg,
            BigDecimal heightCm,
            Integer age,
            Sex sex,
            FitnessLevel fitnessLevel,
            Integer sessionDurationMinutes,
            WeightUnit weightUnit,
            Boolean soundEnabled,
            String language,
            Boolean onboardingCompleted,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            Integer daysPerWeekAvailable,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            BigDecimal bodyFatPercentage,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            SplitType preferredSplitType,
            Instant now
    ) {
        updateProfile(
                fullName,
                weightKg,
                heightCm,
                age,
                sex,
                fitnessLevel,
                sessionDurationMinutes,
                weightUnit,
                soundEnabled,
                null,
                null,
                null,
                language,
                onboardingCompleted,
                primaryGoal,
                trainingExperienceMonths,
                daysPerWeekAvailable,
                equipmentAccess,
                sleepHoursAvg,
                stressLevel,
                recoveryCapacity,
                bodyFatPercentage,
                activityLevel,
                injuriesLimitations,
                priorityMuscleGroups,
                preferredSplitType,
                now
        );
    }

    public void updateProfile(
            String fullName,
            BigDecimal weightKg,
            BigDecimal heightCm,
            Integer age,
            Sex sex,
            FitnessLevel fitnessLevel,
            Integer sessionDurationMinutes,
            WeightUnit weightUnit,
            Boolean soundEnabled,
            SoundProfile soundProfile,
            AccentColor accentColor,
            ThemeMode themeMode,
            String language,
            Boolean onboardingCompleted,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            Integer daysPerWeekAvailable,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            BigDecimal bodyFatPercentage,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            SplitType preferredSplitType,
            Instant now
    ) {
        updateProfile(
                fullName,
                weightKg,
                heightCm,
                age,
                sex,
                fitnessLevel,
                sessionDurationMinutes,
                weightUnit,
                soundEnabled,
                soundProfile,
                accentColor,
                themeMode,
                null,
                language,
                onboardingCompleted,
                primaryGoal,
                trainingExperienceMonths,
                daysPerWeekAvailable,
                equipmentAccess,
                sleepHoursAvg,
                stressLevel,
                recoveryCapacity,
                bodyFatPercentage,
                activityLevel,
                injuriesLimitations,
                priorityMuscleGroups,
                preferredSplitType,
                now
        );
    }

    public void updateProfile(
            String fullName,
            BigDecimal weightKg,
            BigDecimal heightCm,
            Integer age,
            Sex sex,
            FitnessLevel fitnessLevel,
            Integer sessionDurationMinutes,
            WeightUnit weightUnit,
            Boolean soundEnabled,
            SoundProfile soundProfile,
            AccentColor accentColor,
            ThemeMode themeMode,
            ThemePreset themePreset,
            String language,
            Boolean onboardingCompleted,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            Integer daysPerWeekAvailable,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            BigDecimal bodyFatPercentage,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            SplitType preferredSplitType,
            Instant now
    ) {
        if (fullName != null && !fullName.isBlank()) {
            this.fullName = normalizeFullName(fullName);
        }
        if (weightKg != null) {
            this.weightKg = weightKg;
        }
        if (heightCm != null) {
            this.heightCm = heightCm;
        }
        if (age != null) {
            this.age = age;
        }
        if (sex != null) {
            this.sex = sex;
        }
        if (fitnessLevel != null) {
            this.fitnessLevel = fitnessLevel;
        }
        if (sessionDurationMinutes != null) {
            this.sessionDurationMinutes = sessionDurationMinutes;
        }
        if (weightUnit != null) {
            this.weightUnit = weightUnit;
        }
        if (soundEnabled != null) {
            this.soundEnabled = soundEnabled;
        }
        if (soundProfile != null) {
            this.soundProfile = soundProfile;
        }
        if (accentColor != null) {
            this.accentColor = accentColor;
        }
        if (themeMode != null) {
            this.themeMode = themeMode;
        }
        if (themePreset != null) {
            this.themePreset = themePreset;
        }
        if (language != null && !language.isBlank()) {
            this.language = AppLanguage.normalizeCodeOrDefault(language);
        }
        if (primaryGoal != null) {
            this.primaryGoal = primaryGoal;
        }
        if (trainingExperienceMonths != null) {
            this.trainingExperienceMonths = trainingExperienceMonths;
        }
        if (daysPerWeekAvailable != null) {
            this.daysPerWeekAvailable = daysPerWeekAvailable;
        }
        if (equipmentAccess != null) {
            this.equipmentAccess = equipmentAccess;
        }
        if (sleepHoursAvg != null) {
            this.sleepHoursAvg = sleepHoursAvg;
        }
        if (stressLevel != null) {
            this.stressLevel = stressLevel;
        }
        if (recoveryCapacity != null) {
            this.recoveryCapacity = recoveryCapacity;
        }
        if (bodyFatPercentage != null) {
            this.bodyFatPercentage = bodyFatPercentage;
        }
        if (activityLevel != null) {
            this.activityLevel = activityLevel;
        }
        if (injuriesLimitations != null) {
            this.injuriesLimitations = sanitizeStringList(injuriesLimitations);
        }
        if (priorityMuscleGroups != null) {
            this.priorityMuscleGroups = sanitizeStringList(priorityMuscleGroups);
        }
        if (preferredSplitType != null) {
            this.preferredSplitType = preferredSplitType;
        }
        if (onboardingCompleted != null) {
            this.onboardingCompleted = onboardingCompleted;
        } else if (hasCompleteCoreFicha()) {
            this.onboardingCompleted = true;
        }
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void updateAvatarObjectKey(String avatarObjectKey, Instant now) {
        this.avatarObjectKey = (avatarObjectKey != null && !avatarObjectKey.isBlank()) ? avatarObjectKey.trim() : null;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void changePasswordHash(String newPasswordHash, Instant now) {
        this.passwordHash = Objects.requireNonNull(newPasswordHash, "newPasswordHash must not be null");
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void restorePrivacyConsent(
            Instant lgpdConsentAcceptedAt,
            String lgpdConsentVersion,
            Instant healthDataConsentAcceptedAt
    ) {
        this.lgpdConsentAcceptedAt = lgpdConsentAcceptedAt;
        this.lgpdConsentVersion = lgpdConsentVersion;
        this.healthDataConsentAcceptedAt = healthDataConsentAcceptedAt;
    }

    public void restoreFriendCode(String friendCode) {
        this.friendCode = (friendCode != null && !friendCode.isBlank()) ? friendCode.trim().toUpperCase() : null;
    }

    public void restoreEquipmentConfiguration(List<String> missingGymEquipment, List<String> homeEquipment) {
        this.missingGymEquipment = sanitizeStringList(missingGymEquipment);
        this.homeEquipment = sanitizeStringList(homeEquipment);
    }

    public void updateEquipmentConfiguration(
            List<String> missingGymEquipment,
            List<String> homeEquipment,
            Instant now
    ) {
        if (missingGymEquipment != null) {
            this.missingGymEquipment = sanitizeStringList(missingGymEquipment);
        }
        if (homeEquipment != null) {
            this.homeEquipment = sanitizeStringList(homeEquipment);
        }
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void restoreSportsProfile(List<String> practicedSports, String sportFocus) {
        this.practicedSports = sanitizeUpperList(practicedSports, 3);
        this.sportFocus = (sportFocus != null && !sportFocus.isBlank()) ? sportFocus.trim().toUpperCase(Locale.ROOT) : null;
    }

    public void updateSportsProfile(List<String> practicedSports, String sportFocus, Instant now) {
        if (practicedSports != null) {
            this.practicedSports = sanitizeUpperList(practicedSports, 3);
        }
        if (sportFocus != null) {
            this.sportFocus = sportFocus.isBlank() ? null : sportFocus.trim().toUpperCase(Locale.ROOT);
        }
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    private static List<String> sanitizeUpperList(List<String> raw, int maxItems) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return raw.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(s -> s.trim().toUpperCase(Locale.ROOT))
                .distinct()
                .limit(maxItems)
                .toList();
    }

    public String getFriendCode() {
        return friendCode;
    }

    public void updatePrivacyConsent(
            boolean lgpdAccepted,
            boolean healthDataAccepted,
            String policyVersion,
            Instant now
    ) {
        Objects.requireNonNull(now, "now must not be null");
        this.lgpdConsentAcceptedAt = lgpdAccepted ? now : null;
        this.lgpdConsentVersion = lgpdAccepted ? policyVersion : null;
        this.healthDataConsentAcceptedAt = healthDataAccepted ? now : null;
        this.updatedAt = now;
    }

    private boolean hasCompleteCoreFicha() {
        return this.weightKg != null
                && this.heightCm != null
                && this.age != null
                && this.sex != null
                && this.fitnessLevel != null
                && this.sessionDurationMinutes != null
                && this.primaryGoal != null;
    }

    private static List<String> sanitizeStringList(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return raw.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .distinct()
                .toList();
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public BigDecimal getWeightKg() {
        return weightKg;
    }

    public BigDecimal getHeightCm() {
        return heightCm;
    }

    public Integer getAge() {
        return age;
    }

    public Sex getSex() {
        return sex;
    }

    public FitnessLevel getFitnessLevel() {
        return fitnessLevel;
    }

    public Integer getSessionDurationMinutes() {
        return sessionDurationMinutes;
    }

    public WeightUnit getWeightUnit() {
        return weightUnit;
    }

    public boolean isSoundEnabled() {
        return soundEnabled;
    }

    public SoundProfile getSoundProfile() {
        return soundProfile;
    }

    public AccentColor getAccentColor() {
        return accentColor;
    }

    public ThemeMode getThemeMode() {
        return themeMode;
    }

    public ThemePreset getThemePreset() {
        return themePreset;
    }

    public String getAvatarObjectKey() {
        return avatarObjectKey;
    }

    public String getLanguage() {
        return language;
    }

    public AppLanguage getAppLanguage() {
        return AppLanguage.fromCode(language);
    }

    public boolean isOnboardingCompleted() {
        return onboardingCompleted;
    }

    public TrainingGoal getPrimaryGoal() {
        return primaryGoal;
    }

    public Integer getTrainingExperienceMonths() {
        return trainingExperienceMonths;
    }

    public Integer getDaysPerWeekAvailable() {
        return daysPerWeekAvailable;
    }

    public EquipmentAccess getEquipmentAccess() {
        return equipmentAccess;
    }

    public BigDecimal getSleepHoursAvg() {
        return sleepHoursAvg;
    }

    public StressLevel getStressLevel() {
        return stressLevel;
    }

    public RecoveryCapacity getRecoveryCapacity() {
        return recoveryCapacity;
    }

    public BigDecimal getBodyFatPercentage() {
        return bodyFatPercentage;
    }

    public ActivityLevel getActivityLevel() {
        return activityLevel;
    }

    public List<String> getInjuriesLimitations() {
        return injuriesLimitations;
    }

    public List<String> getPriorityMuscleGroups() {
        return priorityMuscleGroups;
    }

    public List<String> getMissingGymEquipment() {
        return missingGymEquipment;
    }

    public List<String> getHomeEquipment() {
        return homeEquipment;
    }

    public List<String> getPracticedSports() {
        return practicedSports;
    }

    public String getSportFocus() {
        return sportFocus;
    }

    public SplitType getPreferredSplitType() {
        return preferredSplitType;
    }

    public Instant getLgpdConsentAcceptedAt() {
        return lgpdConsentAcceptedAt;
    }

    public String getLgpdConsentVersion() {
        return lgpdConsentVersion;
    }

    public Instant getHealthDataConsentAcceptedAt() {
        return healthDataConsentAcceptedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
