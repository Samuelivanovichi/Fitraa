package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.ExerciseJpaEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface ExerciseJpaRepository
        extends JpaRepository<ExerciseJpaEntity, UUID>, JpaSpecificationExecutor<ExerciseJpaEntity> {

    Optional<ExerciseJpaEntity> findByExternalId(String externalId);

    @Query("SELECT DISTINCT e.bodyPart FROM ExerciseJpaEntity e ORDER BY e.bodyPart ASC")
    List<String> findDistinctBodyParts();

    @Query("SELECT DISTINCT e.targetMuscle FROM ExerciseJpaEntity e ORDER BY e.targetMuscle ASC")
    List<String> findDistinctTargetMuscles();

    @Query("SELECT DISTINCT e.equipment FROM ExerciseJpaEntity e ORDER BY e.equipment ASC")
    List<String> findDistinctEquipments();
}
