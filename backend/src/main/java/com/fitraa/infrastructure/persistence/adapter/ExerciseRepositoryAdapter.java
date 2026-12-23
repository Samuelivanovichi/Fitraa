package com.fitraa.infrastructure.persistence.adapter;

import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.PageResult;
import com.fitraa.domain.repository.ExerciseRepository;
import com.fitraa.infrastructure.persistence.entity.ExerciseJpaEntity;
import com.fitraa.infrastructure.persistence.repository.ExerciseJpaRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

@Repository
public class ExerciseRepositoryAdapter implements ExerciseRepository {

    private final ExerciseJpaRepository jpaRepository;

    public ExerciseRepositoryAdapter(ExerciseJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Exercise save(Exercise exercise) {
        ExerciseJpaEntity saved = jpaRepository.saveAndFlush(toEntity(exercise));
        return toDomain(saved);
    }

    @Override
    public Optional<Exercise> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<Exercise> findAllById(Collection<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return jpaRepository.findAllById(ids).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<Exercise> findByExternalId(String externalId) {
        return jpaRepository.findByExternalId(externalId).map(this::toDomain);
    }

    @Override
    public PageResult<Exercise> search(SearchCriteria criteria) {
        Specification<ExerciseJpaEntity> spec = buildSpecification(criteria);
        PageRequest pageable = PageRequest.of(
                criteria.page(),
                criteria.size(),
                Sort.by(Sort.Direction.ASC, "namePt").and(Sort.by(Sort.Direction.ASC, "externalId"))
        );

        Page<ExerciseJpaEntity> page = jpaRepository.findAll(spec, pageable);
        List<Exercise> items = page.getContent().stream().map(this::toDomain).toList();

        return new PageResult<>(
                items,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext(),
                page.hasPrevious()
        );
    }

    @Override
    public List<Exercise> findAll() {
        return jpaRepository.findAll(Sort.by(Sort.Direction.ASC, "namePt"))
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public long count() {
        return jpaRepository.count();
    }

    @Override
    public DistinctFilters findDistinctFilters() {
        return new DistinctFilters(
                jpaRepository.findDistinctBodyParts(),
                jpaRepository.findDistinctTargetMuscles(),
                jpaRepository.findDistinctEquipments()
        );
    }

    private Specification<ExerciseJpaEntity> buildSpecification(SearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (criteria.name() != null && !criteria.name().isBlank()) {
                String pattern = "%" + escapeLike(criteria.name().trim().toLowerCase(Locale.ROOT)) + "%";
                Predicate matchesPt = cb.like(cb.lower(root.get("namePt")), pattern, '\\');
                Predicate matchesEn = cb.like(cb.lower(root.get("nameEn")), pattern, '\\');
                Predicate matchesEs = cb.like(cb.lower(root.get("nameEs")), pattern, '\\');
                predicates.add(cb.or(matchesPt, matchesEn, matchesEs));
            }
            if (criteria.bodyPart() != null && !criteria.bodyPart().isBlank()) {
                predicates.add(cb.equal(
                        root.get("bodyPart"),
                        criteria.bodyPart().trim().toLowerCase(Locale.ROOT)
                ));
            }
            if (criteria.targetMuscle() != null && !criteria.targetMuscle().isBlank()) {
                predicates.add(cb.equal(
                        root.get("targetMuscle"),
                        criteria.targetMuscle().trim().toLowerCase(Locale.ROOT)
                ));
            }
            if (criteria.equipment() != null && !criteria.equipment().isBlank()) {
                predicates.add(cb.equal(
                        root.get("equipment"),
                        criteria.equipment().trim().toLowerCase(Locale.ROOT)
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private String escapeLike(String input) {
        return input
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private ExerciseJpaEntity toEntity(Exercise exercise) {
        ExerciseJpaEntity entity = new ExerciseJpaEntity();
        entity.setId(exercise.getId());
        entity.setExternalId(exercise.getExternalId());
        entity.setNameEn(exercise.getNameEn());
        entity.setNamePt(exercise.getNamePt());
        entity.setNameEs(exercise.getNameEs());
        entity.setBodyPart(exercise.getBodyPart());
        entity.setTargetMuscle(exercise.getTargetMuscle());
        entity.setSecondaryMuscles(new ArrayList<>(exercise.getSecondaryMuscles()));
        entity.setEquipment(exercise.getEquipment());
        entity.setInstructionsPt(new ArrayList<>(exercise.getInstructionsPt()));
        entity.setInstructionsEn(new ArrayList<>(exercise.getInstructionsEn()));
        entity.setInstructionsEs(new ArrayList<>(exercise.getInstructionsEs()));
        entity.setExplanationPt(exercise.getExplanationPt());
        entity.setExplanationEn(exercise.getExplanationEn());
        entity.setExplanationEs(exercise.getExplanationEs());
        entity.setPurposePt(exercise.getPurposePt());
        entity.setPurposeEn(exercise.getPurposeEn());
        entity.setPurposeEs(exercise.getPurposeEs());
        entity.setMediaObjectKey(exercise.getMediaObjectKey());
        entity.setMediaContentType(exercise.getMediaContentType());
        entity.setSourceMediaUrl(exercise.getSourceMediaUrl());
        entity.setCreatedAt(exercise.getCreatedAt());
        entity.setUpdatedAt(exercise.getUpdatedAt());
        return entity;
    }

    private Exercise toDomain(ExerciseJpaEntity entity) {
        return new Exercise(
                entity.getId(),
                entity.getExternalId(),
                entity.getNameEn(),
                entity.getNamePt(),
                entity.getNameEs(),
                entity.getBodyPart(),
                entity.getTargetMuscle(),
                entity.getSecondaryMuscles(),
                entity.getEquipment(),
                entity.getInstructionsPt(),
                entity.getInstructionsEn(),
                entity.getInstructionsEs(),
                entity.getExplanationPt(),
                entity.getExplanationEn(),
                entity.getExplanationEs(),
                entity.getPurposePt(),
                entity.getPurposeEn(),
                entity.getPurposeEs(),
                entity.getMediaObjectKey(),
                entity.getMediaContentType(),
                entity.getSourceMediaUrl(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
