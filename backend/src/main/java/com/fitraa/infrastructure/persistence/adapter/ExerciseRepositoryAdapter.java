package com.fitraa.infrastructure.persistence.adapter;

import com.fitraa.domain.exercise.ExerciseSearchAliasEngine;
import com.fitraa.domain.exercise.ExerciseSpecificationEngine;
import com.fitraa.domain.exercise.ExerciseSpecificationEngine.ExerciseSpec;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.PageResult;
import com.fitraa.domain.repository.ExerciseRepository;
import com.fitraa.infrastructure.persistence.entity.ExerciseJpaEntity;
import com.fitraa.infrastructure.persistence.repository.ExerciseJpaRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

@Repository
public class ExerciseRepositoryAdapter implements ExerciseRepository {

    private record IndexedExercise(
            Exercise exercise,
            String normalizedNamePt,
            String searchDocument,
            ExerciseSpec spec
    ) {
    }

    private final ExerciseJpaRepository jpaRepository;
    private volatile List<Exercise> cachedCatalog;
    private volatile List<IndexedExercise> cachedIndexedCatalog;
    private volatile Map<UUID, Exercise> cachedById;
    private volatile DistinctFilters cachedFilters;

    public ExerciseRepositoryAdapter(ExerciseJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    private void invalidateCatalogCache() {
        this.cachedCatalog = null;
        this.cachedIndexedCatalog = null;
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

    @Override
    public PageResult<Exercise> search(SearchCriteria criteria) {
        findAll();
        List<IndexedExercise> indexedSnapshot = this.cachedIndexedCatalog;
        if (indexedSnapshot != null && !indexedSnapshot.isEmpty()) {
            String fullQueryNorm = criteria.name() != null && !criteria.name().isBlank()
                    ? ExerciseSearchAliasEngine.normalize(criteria.name())
                    : "";
            List<String> queryTokens = ExerciseSearchAliasEngine.tokenizeQuery(criteria.name());
            String bpFilter = criteria.bodyPart() != null && !criteria.bodyPart().isBlank()
                    ? criteria.bodyPart().trim().toLowerCase(Locale.ROOT)
                    : null;
            String tmFilter = criteria.targetMuscle() != null && !criteria.targetMuscle().isBlank()
                    ? criteria.targetMuscle().trim().toLowerCase(Locale.ROOT)
                    : null;
            String eqFilter = criteria.equipment() != null && !criteria.equipment().isBlank()
                    ? criteria.equipment().trim().toLowerCase(Locale.ROOT)
                    : null;

            record ScoredMatch(Exercise exercise, int score) {}
            List<ScoredMatch> matched = new ArrayList<>();
            for (IndexedExercise idx : indexedSnapshot) {
                Exercise ex = idx.exercise();
                if (bpFilter != null && !matchesBodyPartOrGranularGroup(ex, idx.spec(), bpFilter)) {
                    continue;
                }
                if (tmFilter != null && !matchesTargetOrGranularGroup(ex, idx.spec(), tmFilter)) {
                    continue;
                }
                if (eqFilter != null && (ex.getEquipment() == null || !ex.getEquipment().equalsIgnoreCase(eqFilter))) {
                    continue;
                }
                int score = 1;
                if (!queryTokens.isEmpty()) {
                    score = ExerciseSearchAliasEngine.scoreMatch(
                            idx.searchDocument(),
                            idx.normalizedNamePt(),
                            queryTokens,
                            fullQueryNorm
                    );
                    if (score <= 0) {
                        continue;
                    }
                }
                matched.add(new ScoredMatch(ex, score));
            }
            if (!queryTokens.isEmpty()) {
                matched.sort(Comparator.comparingInt(ScoredMatch::score).reversed()
                        .thenComparing(m -> m.exercise().getNamePt() != null ? m.exercise().getNamePt() : ""));
            }
            int page = Math.max(0, Math.min(1000, criteria.page()));
            int size = Math.max(1, Math.min(100, criteria.size()));
            int total = matched.size();
            long rawFrom = (long) page * (long) size;
            int from = (int) Math.min(rawFrom, (long) total);
            int to = (int) Math.min((long) from + size, (long) total);
            int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
            List<Exercise> pageItems = matched.subList(from, to).stream().map(ScoredMatch::exercise).toList();
            return new PageResult<>(
                    pageItems,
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
            List<IndexedExercise> indexed = new ArrayList<>(loaded.size());
            for (Exercise ex : loaded) {
                index.put(ex.getId(), ex);
                indexed.add(new IndexedExercise(
                        ex,
                        ExerciseSearchAliasEngine.normalize(ex.getNamePt()),
                        ExerciseSearchAliasEngine.buildSearchDocument(
                                ex.getNamePt(),
                                ex.getNameEn(),
                                ex.getBodyPart(),
                                ex.getTargetMuscle(),
                                ex.getEquipment()
                        ),
                        ExerciseSpecificationEngine.classify(ex)
                ));
            }
            this.cachedById = Collections.unmodifiableMap(index);
            this.cachedIndexedCatalog = List.copyOf(indexed);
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

    private static boolean matchesBodyPartOrGranularGroup(Exercise ex, ExerciseSpec spec, String filterLower) {
        if (ex.getBodyPart() != null && ex.getBodyPart().equalsIgnoreCase(filterLower)) {
            return true;
        }
        return matchesGranularGroup(spec, filterLower);
    }

    private static boolean matchesTargetOrGranularGroup(Exercise ex, ExerciseSpec spec, String filterLower) {
        if (ex.getTargetMuscle() != null && ex.getTargetMuscle().equalsIgnoreCase(filterLower)) {
            return true;
        }
        return matchesGranularGroup(spec, filterLower);
    }

    private static boolean matchesGranularGroup(ExerciseSpec spec, String filterLower) {
        String key = filterLower.toUpperCase(Locale.ROOT);
        return switch (key) {
            case "MOBILITY" -> spec.realMobility();
            case "WARMUP" -> spec.warmupFriendly();
            case "ATHLETE" -> spec.athleteSpecific();
            case "CHEST", "BACK", "TRAPS", "SHOULDERS", "BICEPS", "TRICEPS", "FOREARMS",
                 "QUADS", "HAMSTRINGS", "GLUTES", "ADDUCTORS_ABDUCTORS", "CALVES", "ABS_CORE", "CARDIO" ->
                    key.equals(spec.granularGroupKey());
            default -> false;
        };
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

    private static String internSafe(String value) {
        return value != null ? value.intern() : null;
    }

    private Exercise toDomain(ExerciseJpaEntity entity) {
        return new Exercise(
                entity.getId(),
                entity.getExternalId(),
                entity.getNameEn(),
                entity.getNamePt(),
                entity.getNameEs(),
                internSafe(entity.getBodyPart()),
                internSafe(entity.getTargetMuscle()),
                entity.getSecondaryMuscles(),
                internSafe(entity.getEquipment()),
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
                internSafe(entity.getMediaContentType()),
                entity.getSourceMediaUrl(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
