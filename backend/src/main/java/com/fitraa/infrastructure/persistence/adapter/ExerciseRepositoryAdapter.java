package com.fitraa.infrastructure.persistence.adapter;

import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.PageResult;
import com.fitraa.domain.repository.ExerciseRepository;
import com.fitraa.infrastructure.persistence.entity.ExerciseJpaEntity;
import com.fitraa.infrastructure.persistence.repository.ExerciseJpaRepository;
import jakarta.persistence.criteria.Predicate;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

@Repository
public class ExerciseRepositoryAdapter implements ExerciseRepository {

    private final ExerciseJpaRepository jpaRepository;
    private volatile List<Exercise> cachedCatalog;
    private volatile Map<UUID, Exercise> cachedById;
    private volatile DistinctFilters cachedFilters;

    public ExerciseRepositoryAdapter(ExerciseJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    private void invalidateCatalogCache() {
        this.cachedCatalog = null;
        this.cachedById = null;
        this.cachedFilters = null;
    }

    @Override
    public Exercise save(Exercise exercise) {
        ExerciseJpaEntity saved = jpaRepository.saveAndFlush(toEntity(exercise));
        invalidateCatalogCache();
        return toDomain(saved);
    }

    @Override
    public Optional<Exercise> findById(UUID id) {
        Map<UUID, Exercise> byId = this.cachedById;
        if (byId != null && id != null) {
            Exercise hit = byId.get(id);
            if (hit != null) {
                return Optional.of(hit);
            }
        }
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<Exercise> findAllById(Collection<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Map<UUID, Exercise> byId = this.cachedById;
        if (byId != null && !byId.isEmpty()) {
            List<Exercise> hits = new ArrayList<>(ids.size());
            boolean allFound = true;
            for (UUID id : ids) {
                Exercise ex = byId.get(id);
                if (ex == null) {
                    allFound = false;
                    break;
                }
                hits.add(ex);
            }
            if (allFound) {
                return hits;
            }
        }
        return jpaRepository.findAllById(ids).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<Exercise> findByExternalId(String externalId) {
        return jpaRepository.findByExternalId(externalId).map(this::toDomain);
    }

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    private static String normalizeText(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String decomposed = Normalizer.normalize(raw.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return COMBINING_MARKS.matcher(decomposed).replaceAll("");
    }

    @Override
    public PageResult<Exercise> search(SearchCriteria criteria) {
        List<Exercise> snapshot = findAll();
        if (snapshot != null && !snapshot.isEmpty()) {
            String nameFilter = criteria.name() != null && !criteria.name().isBlank()
                    ? normalizeText(criteria.name())
                    : null;
            String bpFilter = criteria.bodyPart() != null && !criteria.bodyPart().isBlank()
                    ? criteria.bodyPart().trim().toLowerCase(Locale.ROOT)
                    : null;
            String tmFilter = criteria.targetMuscle() != null && !criteria.targetMuscle().isBlank()
                    ? criteria.targetMuscle().trim().toLowerCase(Locale.ROOT)
                    : null;
            String eqFilter = criteria.equipment() != null && !criteria.equipment().isBlank()
                    ? criteria.equipment().trim().toLowerCase(Locale.ROOT)
                    : null;

            String[] tokens = nameFilter != null ? nameFilter.split("\\s+") : null;

            List<Exercise> matched = new ArrayList<>();
            for (Exercise ex : snapshot) {
                if (bpFilter != null && (ex.getBodyPart() == null || !ex.getBodyPart().equalsIgnoreCase(bpFilter))) {
                    continue;
                }
                if (tmFilter != null && (ex.getTargetMuscle() == null || !ex.getTargetMuscle().equalsIgnoreCase(tmFilter))) {
                    continue;
                }
                if (eqFilter != null && (ex.getEquipment() == null || !ex.getEquipment().equalsIgnoreCase(eqFilter))) {
                    continue;
                }
                if (tokens != null && tokens.length > 0) {
                    String haystack = normalizeText(
                            (ex.getNamePt() != null ? ex.getNamePt() : "") + " "
                            + (ex.getNameEn() != null ? ex.getNameEn() : "") + " "
                            + (ex.getTargetMuscle() != null ? ex.getTargetMuscle() : "") + " "
                            + (ex.getBodyPart() != null ? ex.getBodyPart() : "") + " "
                            + (ex.getEquipment() != null ? ex.getEquipment() : "")
                    );
                    boolean allMatch = true;
                    for (String tk : tokens) {
                        if (!tk.isEmpty() && !haystack.contains(tk)) {
                            allMatch = false;
                            break;
                        }
                    }
                    if (!allMatch) {
                        continue;
                    }
                }
                matched.add(ex);
            }
            int page = Math.max(0, criteria.page());
            int size = Math.max(1, criteria.size());
            int total = matched.size();
            int from = Math.min(page * size, total);
            int to = Math.min(from + size, total);
            int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
            return new PageResult<>(
                    matched.subList(from, to),
                    page,
                    size,
                    total,
                    totalPages,
                    to < total,
                    page > 0 && total > 0
            );
        }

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
        List<Exercise> snapshot = this.cachedCatalog;
        if (snapshot != null && !snapshot.isEmpty()) {
            return snapshot;
        }
        List<Exercise> loaded = jpaRepository.findAll(Sort.by(Sort.Direction.ASC, "namePt"))
                .stream()
                .map(this::toDomain)
                .toList();
        if (!loaded.isEmpty()) {
            Map<UUID, Exercise> index = new LinkedHashMap<>(loaded.size() * 2);
            for (Exercise ex : loaded) {
                index.put(ex.getId(), ex);
            }
            this.cachedById = Collections.unmodifiableMap(index);
            this.cachedCatalog = List.copyOf(loaded);
            return this.cachedCatalog;
        }
        return loaded;
    }

    @Override
    public long count() {
        List<Exercise> snapshot = this.cachedCatalog;
        if (snapshot != null && !snapshot.isEmpty()) {
            return snapshot.size();
        }
        return jpaRepository.count();
    }

    @Override
    public DistinctFilters findDistinctFilters() {
        DistinctFilters filters = this.cachedFilters;
        if (filters != null) {
            return filters;
        }
        DistinctFilters loaded = new DistinctFilters(
                jpaRepository.findDistinctBodyParts(),
                jpaRepository.findDistinctTargetMuscles(),
                jpaRepository.findDistinctEquipments()
        );
        this.cachedFilters = loaded;
        return loaded;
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
