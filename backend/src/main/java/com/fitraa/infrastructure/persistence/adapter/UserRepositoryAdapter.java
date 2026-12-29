package com.fitraa.infrastructure.persistence.adapter;

import com.fitraa.domain.model.User;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.infrastructure.persistence.entity.UserJpaEntity;
import com.fitraa.infrastructure.persistence.repository.UserJpaRepository;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepositoryAdapter implements UserRepository {

    private static final String FRIEND_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom FRIEND_CODE_RANDOM = new SecureRandom();

    private final UserJpaRepository jpaRepository;

    public UserRepositoryAdapter(UserJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public User save(User user) {
        UserJpaEntity saved = jpaRepository.saveAndFlush(toEntity(user));
        return toDomain(saved);
    }

    @Override
    public Optional<User> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<User> findByEmail(String normalizedEmail) {
        return jpaRepository.findByEmail(normalizedEmail).map(this::toDomain);
    }

    @Override
    public boolean existsByEmail(String normalizedEmail) {
        return jpaRepository.existsByEmail(normalizedEmail);
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
        jpaRepository.flush();
    }

    private UserJpaEntity toEntity(User user) {
        UserJpaEntity entity = new UserJpaEntity();
        entity.setId(user.getId());
        entity.setEmail(user.getEmail());
        entity.setPasswordHash(user.getPasswordHash());
        entity.setFullName(user.getFullName());
        entity.setWeightKg(user.getWeightKg());
        entity.setHeightCm(user.getHeightCm());
        entity.setAge(user.getAge() != null ? user.getAge().shortValue() : null);
        entity.setSex(user.getSex());
        entity.setFitnessLevel(user.getFitnessLevel());
        entity.setSessionDurationMinutes(
                user.getSessionDurationMinutes() != null ? user.getSessionDurationMinutes().shortValue() : null
        );
        entity.setWeightUnit(user.getWeightUnit());
        entity.setSoundEnabled(user.isSoundEnabled());
        entity.setSoundProfile(user.getSoundProfile());
        entity.setAccentColor(user.getAccentColor());
        entity.setThemeMode(user.getThemeMode());
        entity.setThemePreset(user.getThemePreset());
        entity.setAvatarObjectKey(user.getAvatarObjectKey());
        entity.setLanguage(user.getLanguage());
        entity.setOnboardingCompleted(user.isOnboardingCompleted());
        entity.setPrimaryGoal(user.getPrimaryGoal());
        entity.setTrainingExperienceMonths(
                user.getTrainingExperienceMonths() != null ? user.getTrainingExperienceMonths().shortValue() : null
        );
        entity.setDaysPerWeekAvailable(
                user.getDaysPerWeekAvailable() != null ? user.getDaysPerWeekAvailable().shortValue() : null
        );
        entity.setEquipmentAccess(user.getEquipmentAccess());
        entity.setSleepHoursAvg(user.getSleepHoursAvg());
        entity.setStressLevel(user.getStressLevel());
        entity.setRecoveryCapacity(user.getRecoveryCapacity());
        entity.setBodyFatPercentage(user.getBodyFatPercentage());
        entity.setActivityLevel(user.getActivityLevel());
        entity.setInjuriesLimitations(new ArrayList<>(user.getInjuriesLimitations()));
        entity.setPriorityMuscleGroups(new ArrayList<>(user.getPriorityMuscleGroups()));
        entity.setMissingGymEquipment(new ArrayList<>(user.getMissingGymEquipment()));
        entity.setHomeEquipment(new ArrayList<>(user.getHomeEquipment()));
        entity.setPracticedSports(new ArrayList<>(user.getPracticedSports()));
        entity.setSportFocus(user.getSportFocus());
        entity.setPreferredSplitType(user.getPreferredSplitType());
        entity.setLgpdConsentAcceptedAt(user.getLgpdConsentAcceptedAt());
        entity.setLgpdConsentVersion(user.getLgpdConsentVersion());
        entity.setHealthDataConsentAcceptedAt(user.getHealthDataConsentAcceptedAt());
        String resolvedCode = user.getFriendCode();
        if (resolvedCode == null || resolvedCode.isBlank()) {
            resolvedCode = jpaRepository.findById(user.getId())
                    .map(UserJpaEntity::getFriendCode)
                    .filter(c -> c != null && !c.isBlank())
                    .orElseGet(this::generateUniqueFriendCode);
        }
        entity.setFriendCode(resolvedCode);
        entity.setCreatedAt(user.getCreatedAt());
        entity.setUpdatedAt(user.getUpdatedAt());
        return entity;
    }

    private String generateUniqueFriendCode() {
        for (int attempt = 0; attempt < 12; attempt++) {
            StringBuilder sb = new StringBuilder("FIT-");
            for (int i = 0; i < 6; i++) {
                sb.append(FRIEND_CODE_ALPHABET.charAt(FRIEND_CODE_RANDOM.nextInt(FRIEND_CODE_ALPHABET.length())));
            }
            String candidate = sb.toString();
            if (!jpaRepository.existsByFriendCodeIgnoreCase(candidate)) {
                return candidate;
            }
        }
        return "FIT-" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
    }

    private User toDomain(UserJpaEntity entity) {
        User domain = new User(
                entity.getId(),
                entity.getEmail(),
                entity.getPasswordHash(),
                entity.getFullName(),
                entity.getWeightKg(),
                entity.getHeightCm(),
                entity.getAge() != null ? entity.getAge().intValue() : null,
                entity.getSex(),
                entity.getFitnessLevel(),
                entity.getSessionDurationMinutes() != null ? entity.getSessionDurationMinutes().intValue() : null,
                entity.getWeightUnit(),
                entity.isSoundEnabled(),
                entity.getSoundProfile(),
                entity.getAccentColor(),
                entity.getThemeMode(),
                entity.getThemePreset(),
                entity.getAvatarObjectKey(),
                entity.getLanguage(),
                entity.isOnboardingCompleted(),
                entity.getPrimaryGoal(),
                entity.getTrainingExperienceMonths() != null ? entity.getTrainingExperienceMonths().intValue() : null,
                entity.getDaysPerWeekAvailable() != null ? entity.getDaysPerWeekAvailable().intValue() : null,
                entity.getEquipmentAccess(),
                entity.getSleepHoursAvg(),
                entity.getStressLevel(),
                entity.getRecoveryCapacity(),
                entity.getBodyFatPercentage(),
                entity.getActivityLevel(),
                entity.getInjuriesLimitations() != null ? entity.getInjuriesLimitations() : List.of(),
                entity.getPriorityMuscleGroups() != null ? entity.getPriorityMuscleGroups() : List.of(),
                entity.getPreferredSplitType(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
        domain.restorePrivacyConsent(
                entity.getLgpdConsentAcceptedAt(),
                entity.getLgpdConsentVersion(),
                entity.getHealthDataConsentAcceptedAt()
        );
        domain.restoreFriendCode(entity.getFriendCode());
        domain.restoreEquipmentConfiguration(
                entity.getMissingGymEquipment() != null ? entity.getMissingGymEquipment() : List.of(),
                entity.getHomeEquipment() != null ? entity.getHomeEquipment() : List.of()
        );
        domain.restoreSportsProfile(
                entity.getPracticedSports() != null ? entity.getPracticedSports() : List.of(),
                entity.getSportFocus()
        );
        return domain;
    }
}
