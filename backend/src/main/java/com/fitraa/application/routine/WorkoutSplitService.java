package com.fitraa.application.routine;

import com.fitraa.application.calendar.AnnualCalendarService;
import com.fitraa.domain.exception.BusinessRuleException;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.WorkoutItem;
import com.fitraa.domain.model.WorkoutItemRole;
import com.fitraa.domain.model.WorkoutSplit;
import com.fitraa.domain.repository.ExerciseRepository;
import com.fitraa.domain.repository.SharedWorkoutRepository;
import com.fitraa.domain.repository.SplitDayRepository;
import com.fitraa.domain.repository.TrainingLogRepository;
import com.fitraa.domain.repository.WorkoutItemRepository;
import com.fitraa.domain.repository.WorkoutSplitRepository;
import com.fitraa.domain.security.OwnershipGuard;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkoutSplitService {

    private final WorkoutSplitRepository splitRepository;
    private final SplitDayRepository splitDayRepository;
    private final WorkoutItemRepository workoutItemRepository;
    private final ExerciseRepository exerciseRepository;
    private final SharedWorkoutRepository sharedWorkoutRepository;
    private final TrainingLogRepository trainingLogRepository;
    private final AnnualCalendarService annualCalendarService;
    private final WorkoutSplitAssembler assembler;

    public WorkoutSplitService(
            WorkoutSplitRepository splitRepository,
            SplitDayRepository splitDayRepository,
            WorkoutItemRepository workoutItemRepository,
            ExerciseRepository exerciseRepository,
            SharedWorkoutRepository sharedWorkoutRepository,
            TrainingLogRepository trainingLogRepository,
            AnnualCalendarService annualCalendarService,
            WorkoutSplitAssembler assembler
    ) {
        this.splitRepository = splitRepository;
        this.splitDayRepository = splitDayRepository;
        this.workoutItemRepository = workoutItemRepository;
        this.exerciseRepository = exerciseRepository;
        this.sharedWorkoutRepository = sharedWorkoutRepository;
        this.trainingLogRepository = trainingLogRepository;
        this.annualCalendarService = annualCalendarService;
        this.assembler = assembler;
    }

    private static final int MAX_SPLITS_PER_USER = 30;
    private static final int MAX_ITEMS_PER_DAY = 30;

    @Transactional
    public WorkoutSplitDetailView createSplit(UUID authenticatedUserId, CreateSplitCommand command) {
        Instant now = Instant.now();

        List<WorkoutSplit> existingSplits = splitRepository.findAllByUserId(authenticatedUserId);
        if (existingSplits.size() >= MAX_SPLITS_PER_USER) {
            throw new BusinessRuleException(
                    "max-splits-reached",
                    "Limite de " + MAX_SPLITS_PER_USER + " rotinas atingido. Exclua uma rotina antiga antes de criar outra."
            );
        }

        List<DayInput> effectiveDays = (command.days() != null && !command.days().isEmpty())
                ? normalizeAndCompleteWeek(command.days())
                : buildDefaultWeekSkeleton(command.splitType(), command.daysPerWeek());

        int actualTrainingDays = countTrainingDays(effectiveDays);
        if (actualTrainingDays < 1) {
            throw new BusinessRuleException(
                    "at-least-one-training-day",
                    "A rotina deve possuir pelo menos 1 dia de treino na semana."
            );
        }
        validateRestDaysHaveNoItems(effectiveDays);

        boolean shouldActivate = command.activate();
        if (shouldActivate && existingSplits.stream().anyMatch(WorkoutSplit::isActive)) {
            splitRepository.deactivateAllByUserId(authenticatedUserId, now);
        }

        WorkoutSplit split = WorkoutSplit.createNew(
                authenticatedUserId,
                command.name(),
                command.description(),
                command.splitType(),
                actualTrainingDays,
                shouldActivate,
                command.generatedByLocalAi(),
                command.aiRationale(),
                now
        );
        WorkoutSplit savedSplit = splitRepository.insertNew(split);

        PersistedDaysAndItems persisted = persistDaysAndItems(savedSplit.getId(), effectiveDays, now);
        if (shouldActivate) {
            annualCalendarService.syncAnnualCalendarOnly(
                    authenticatedUserId,
                    LocalDate.now().getYear(),
                    savedSplit,
                    persisted.days()
            );
        }
        return assembler.toDetailView(savedSplit, persisted.days(), persisted.items());
    }

    @Transactional(readOnly = true)
    public List<WorkoutSplitSummaryView> listSplits(UUID authenticatedUserId) {
        List<WorkoutSplit> splits = splitRepository.findAllByUserId(authenticatedUserId);
        if (splits.isEmpty()) {
            return List.of();
        }

        List<UUID> splitIds = splits.stream().map(WorkoutSplit::getId).toList();
        Map<UUID, List<SplitDay>> daysBySplitId = splitDayRepository
                .findByWorkoutSplitIdInOrderByDayOfWeekAsc(splitIds)
                .stream()
                .collect(Collectors.groupingBy(SplitDay::getWorkoutSplitId));

        List<WorkoutSplitSummaryView> summaries = new ArrayList<>(splits.size());
        for (WorkoutSplit split : splits) {
            List<SplitDay> days = daysBySplitId.getOrDefault(split.getId(), List.of());
            int restCount = (int) days.stream().filter(SplitDay::isRestDay).count();
            int trainingCount = days.size() - restCount;
            summaries.add(new WorkoutSplitSummaryView(
                    split.getId(),
                    split.getName(),
                    split.getDescription(),
                    split.getSplitType(),
                    split.getDaysPerWeek(),
                    split.isActive(),
                    split.isGeneratedByLocalAi(),
                    trainingCount,
                    restCount,
                    split.getCreatedAt(),
                    split.getUpdatedAt()
            ));
        }

        return summaries;
    }

    @Transactional(readOnly = true)
    public WorkoutSplitDetailView getSplit(UUID authenticatedUserId, UUID splitId) {
        WorkoutSplit split = loadOwnedSplit(authenticatedUserId, splitId);
        return assembler.toDetailView(split);
    }

    @Transactional
    public WorkoutSplitDetailView updateSplit(UUID authenticatedUserId, UUID splitId, UpdateSplitCommand command) {
        Instant now = Instant.now();
        WorkoutSplit split = loadOwnedSplit(authenticatedUserId, splitId);
        List<SplitDay> existingDays = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(splitId);

        boolean hasDaysUpdate = command.days() != null && !command.days().isEmpty();
        List<DayInput> normalizedDays = null;
        int effectiveDaysPerWeek;

        if (hasDaysUpdate) {
            normalizedDays = normalizeAndCompleteWeek(command.days());
            effectiveDaysPerWeek = countTrainingDays(normalizedDays);
            if (effectiveDaysPerWeek < 1) {
                throw new BusinessRuleException(
                        "at-least-one-training-day",
                        "A rotina deve possuir pelo menos 1 dia de treino na semana."
                );
            }
            validateRestDaysHaveNoItems(normalizedDays);
            validateAllExercisesExist(normalizedDays);
        } else {
            int actualTrainingDays = (int) existingDays.stream().filter(d -> !d.isRestDay()).count();
            effectiveDaysPerWeek = actualTrainingDays > 0 ? actualTrainingDays : command.daysPerWeek();
        }

        split.updateDetails(
                command.name(),
                command.description(),
                command.splitType(),
                effectiveDaysPerWeek,
                now
        );
        WorkoutSplit saved = splitRepository.save(split);

        if (hasDaysUpdate) {
            Map<Integer, SplitDay> existingByDow = existingDays.stream()
                    .collect(Collectors.toMap(SplitDay::getDayOfWeek, Function.identity()));

            List<SplitDay> daysToInsert = new ArrayList<>();
            List<SplitDay> daysToUpdate = new ArrayList<>();
            List<SplitDay> finalDays = new ArrayList<>(7);
            List<UUID> existingDayIdsToClear = new ArrayList<>();
            List<WorkoutItem> allNewItems = new ArrayList<>();

            for (DayInput input : normalizedDays) {
                SplitDay day = existingByDow.get(input.dayOfWeek());
                if (day == null) {
                    day = SplitDay.createNew(splitId, input.dayOfWeek(), input.name(), input.restDay(), input.notes(), now);
                    daysToInsert.add(day);
                } else {
                    day.update(input.name(), input.restDay(), input.notes(), now);
                    daysToUpdate.add(day);
                    existingDayIdsToClear.add(day.getId());
                }
                finalDays.add(day);

                if (!input.restDay() && input.items() != null && !input.items().isEmpty()) {
                    allNewItems.addAll(buildWorkoutItems(day.getId(), input.items(), now));
                }
            }

            if (!daysToInsert.isEmpty()) {
                splitDayRepository.insertAllNew(daysToInsert);
            }
            if (!daysToUpdate.isEmpty()) {
                splitDayRepository.saveAll(daysToUpdate);
            }
            if (!existingDayIdsToClear.isEmpty()) {
                workoutItemRepository.deleteAllBySplitDayIdIn(existingDayIdsToClear);
            }
            if (!allNewItems.isEmpty()) {
                workoutItemRepository.insertAllNew(allNewItems);
            }
            finalDays.sort(Comparator.comparingInt(SplitDay::getDayOfWeek));
            return assembler.toDetailView(saved, finalDays, allNewItems);
        }

        return assembler.toDetailView(saved);
    }

    @Transactional
    public WorkoutSplitDetailView activateSplit(UUID authenticatedUserId, UUID splitId) {
        Instant now = Instant.now();
        WorkoutSplit target = loadOwnedSplit(authenticatedUserId, splitId);
        if (!target.isActive()) {
            splitRepository.deactivateAllByUserId(authenticatedUserId, now);
            target.activate(now);
            target = splitRepository.save(target);
        }
        // Immediately sync the current year's annual calendar & today's planned workouts to this routine
        List<SplitDay> days = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(target.getId());
        annualCalendarService.syncAnnualCalendarOnly(
                authenticatedUserId,
                LocalDate.now().getYear(),
                target,
                days
        );
        List<UUID> dayIds = days.stream().map(SplitDay::getId).toList();
        List<WorkoutItem> items = workoutItemRepository.findBySplitDayIdInOrderByOrderIndexAsc(dayIds);
        return assembler.toDetailView(target, days, items);
    }

    @Transactional
    public WorkoutSplitDetailView duplicateSplit(UUID authenticatedUserId, UUID splitId, String customName) {
        Instant now = Instant.now();
        WorkoutSplit source = loadOwnedSplit(authenticatedUserId, splitId);
        List<SplitDay> sourceDays = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(source.getId());
        List<UUID> sourceDayIds = sourceDays.stream().map(SplitDay::getId).toList();
        List<WorkoutItem> sourceItems = workoutItemRepository.findBySplitDayIdInOrderByOrderIndexAsc(sourceDayIds);

        Map<UUID, List<WorkoutItem>> itemsByDayId = new LinkedHashMap<>();
        for (WorkoutItem item : sourceItems) {
            itemsByDayId.computeIfAbsent(item.getSplitDayId(), k -> new ArrayList<>()).add(item);
        }

        String copyName = (customName != null && !customName.isBlank())
                ? customName.trim()
                : buildCopyName(source.getName());

        WorkoutSplit copySplit = WorkoutSplit.createNew(
                authenticatedUserId,
                copyName,
                source.getDescription(),
                source.getSplitType(),
                source.getDaysPerWeek(),
                false,
                false,
                null,
                now
        );
        WorkoutSplit savedCopy = splitRepository.insertNew(copySplit);

        List<SplitDay> copiedDays = new ArrayList<>();
        List<WorkoutItem> copiedItems = new ArrayList<>();

        for (SplitDay srcDay : sourceDays) {
            SplitDay copyDay = SplitDay.createNew(
                    savedCopy.getId(),
                    srcDay.getDayOfWeek(),
                    srcDay.getName(),
                    srcDay.isRestDay(),
                    srcDay.getNotes(),
                    now
            );
            copiedDays.add(copyDay);

            for (WorkoutItem srcItem : itemsByDayId.getOrDefault(srcDay.getId(), List.of())) {
                WorkoutItem copyItem = WorkoutItem.createNew(
                        copyDay.getId(),
                        srcItem.getExerciseId(),
                        srcItem.getOrderIndex(),
                        srcItem.getSetMode(),
                        srcItem.getTrainingTechnique(),
                        srcItem.getCadence(),
                        srcItem.getSupersetGroup(),
                        srcItem.getSetsCount(),
                        srcItem.getRepsTarget(),
                        srcItem.getWorkSeconds(),
                        srcItem.getRestSeconds(),
                        srcItem.getIntraRestSeconds(),
                        srcItem.getClustersPerSet(),
                        srcItem.getTargetWeight(),
                        srcItem.getNotes(),
                        now
                );
                copyItem.restoreItemRole(srcItem.getItemRole());
                copiedItems.add(copyItem);
            }
        }

        splitDayRepository.insertAllNew(copiedDays);
        if (!copiedItems.isEmpty()) {
            workoutItemRepository.insertAllNew(copiedItems);
        }

        return assembler.toDetailView(savedCopy, copiedDays, copiedItems);
    }

    @Transactional
    public void deleteSplit(UUID authenticatedUserId, UUID splitId) {
        Instant now = Instant.now();
        WorkoutSplit split = loadOwnedSplit(authenticatedUserId, splitId);
        boolean wasActive = split.isActive();

        // Remove shared codes tied to this split in a single bulk DELETE (indexed FK)
        sharedWorkoutRepository.deleteAllBySourceSplitId(split.getId());

        if (!wasActive) {
            // Inactive routine: just clear any lingering uncompleted logs for it and drop split directly
            trainingLogRepository.deleteUncompletedStandardByUserIdAndSplitId(authenticatedUserId, split.getId());
            splitRepository.deleteById(split.getId());
            return;
        }

        // Check remaining routines BEFORE deleting 365 calendar rows so we can overwrite in-place when another exists
        List<WorkoutSplit> remaining = splitRepository.findAllByUserId(authenticatedUserId).stream()
                .filter(s -> !s.getId().equals(split.getId()))
                .toList();

        if (!remaining.isEmpty()) {
            splitRepository.deleteById(split.getId());
            WorkoutSplit nextActive = remaining.stream()
                    .max(Comparator.comparing(WorkoutSplit::getUpdatedAt))
                    .orElse(remaining.get(0));
            nextActive.activate(now);
            nextActive = splitRepository.save(nextActive);
            List<SplitDay> nextDays = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(nextActive.getId());
            // Overwrites current year's uncompleted STANDARD rows in-place via single UNNEST upsert!
            annualCalendarService.syncAnnualCalendarOnly(
                    authenticatedUserId,
                    LocalDate.now().getYear(),
                    nextActive,
                    nextDays
            );
            // Clean any remaining orphaned uncompleted rows (e.g. other years)
            trainingLogRepository.deleteOrphanedUncompletedStandardByUserId(authenticatedUserId);
        } else {
            trainingLogRepository.deleteUncompletedStandardByUserIdAndSplitId(authenticatedUserId, split.getId());
            splitRepository.deleteById(split.getId());
            trainingLogRepository.deleteOrphanedUncompletedStandardByUserId(authenticatedUserId);
        }
    }

    @Transactional
    public SplitDayView upsertDay(
            UUID authenticatedUserId,
            UUID splitId,
            int dayOfWeek,
            UpsertDayCommand command
    ) {
        Instant now = Instant.now();
        WorkoutSplit split = loadOwnedSplit(authenticatedUserId, splitId);

        List<SplitDay> allDays = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(splitId);
        int otherTrainingDays = (int) allDays.stream()
                .filter(d -> d.getDayOfWeek() != dayOfWeek && !d.isRestDay())
                .count();
        int resultingTrainingDays = otherTrainingDays + (command.restDay() ? 0 : 1);
        if (resultingTrainingDays < 1) {
            throw new BusinessRuleException(
                    "at-least-one-training-day",
                    "A rotina deve manter pelo menos 1 dia de treino na semana."
            );
        }

        SplitDay day = allDays.stream()
                .filter(d -> d.getDayOfWeek() == dayOfWeek)
                .findFirst()
                .map(existing -> {
                    existing.update(command.name(), command.restDay(), command.notes(), now);
                    return splitDayRepository.save(existing);
                })
                .orElseGet(() -> {
                    SplitDay created = SplitDay.createNew(
                            splitId,
                            dayOfWeek,
                            command.name(),
                            command.restDay(),
                            command.notes(),
                            now
                    );
                    return splitDayRepository.save(created);
                });

        if (split.getDaysPerWeek() != resultingTrainingDays) {
            split.updateDaysPerWeek(resultingTrainingDays, now);
            splitRepository.save(split);
        }

        if (day.isRestDay()) {
            workoutItemRepository.deleteAllBySplitDayId(day.getId());
            if (split.isActive()) {
                List<SplitDay> updatedDays = allDays.stream()
                        .map(d -> d.getDayOfWeek() == dayOfWeek ? day : d)
                        .toList();
                annualCalendarService.syncAnnualCalendarOnly(
                        authenticatedUserId,
                        LocalDate.now().getYear(),
                        split,
                        updatedDays
                );
            }
            return new SplitDayView(day.getId(), day.getDayOfWeek(), day.getName(), true, day.getNotes(), List.of());
        }

        if (split.isActive()) {
            List<SplitDay> updatedDays = allDays.stream()
                    .map(d -> d.getDayOfWeek() == dayOfWeek ? day : d)
                    .toList();
            annualCalendarService.syncAnnualCalendarOnly(
                    authenticatedUserId,
                    LocalDate.now().getYear(),
                    split,
                    updatedDays
            );
        }

        List<WorkoutItem> items = workoutItemRepository.findBySplitDayIdOrderByOrderIndexAsc(day.getId());
        return new SplitDayView(
                day.getId(),
                day.getDayOfWeek(),
                day.getName(),
                false,
                day.getNotes(),
                assembler.toItemViews(items)
        );
    }

    @Transactional
    public WorkoutItemView addItem(
            UUID authenticatedUserId,
            UUID splitId,
            UUID dayId,
            WorkoutItemInput input
    ) {
        Instant now = Instant.now();
        loadOwnedSplit(authenticatedUserId, splitId);
        SplitDay day = loadDayForSplit(splitId, dayId);

        if (day.isRestDay()) {
            throw new BusinessRuleException(
                    "rest-day-cannot-have-items",
                    "Não é possível adicionar exercícios em um dia marcado como descanso."
            );
        }

        Exercise exercise = exerciseRepository.findById(input.exerciseId())
                .orElseThrow(() -> new ResourceNotFoundException("Exercício informado não foi encontrado."));

        List<WorkoutItem> existingItems = workoutItemRepository.findBySplitDayIdOrderByOrderIndexAsc(dayId);
        if (existingItems.size() >= MAX_ITEMS_PER_DAY) {
            throw new BusinessRuleException(
                    "max-items-per-day",
                    "Limite de " + MAX_ITEMS_PER_DAY + " exercícios por dia atingido."
            );
        }
        int nextOrderIndex = existingItems.isEmpty()
                ? 0
                : existingItems.get(existingItems.size() - 1).getOrderIndex() + 1;

        WorkoutItem item = WorkoutItem.createNew(
                dayId,
                exercise.getId(),
                nextOrderIndex,
                input.setMode(),
                input.trainingTechnique(),
                input.cadence(),
                input.supersetGroup(),
                input.setsCount(),
                input.repsTarget(),
                input.workSeconds(),
                input.restSeconds(),
                input.intraRestSeconds(),
                input.clustersPerSet(),
                input.targetWeight(),
                input.notes(),
                now
        );
        item.updateItemRole(input.itemRole(), now);

        WorkoutItem saved = workoutItemRepository.insertNew(item);
        return assembler.toItemView(saved, exercise);
    }

    @Transactional
    public WorkoutItemView updateItem(
            UUID authenticatedUserId,
            UUID splitId,
            UUID dayId,
            UUID itemId,
            WorkoutItemInput input
    ) {
        Instant now = Instant.now();
        loadOwnedSplit(authenticatedUserId, splitId);
        loadDayForSplit(splitId, dayId);

        WorkoutItem item = loadItemForDay(dayId, itemId);
        Exercise exercise = exerciseRepository.findById(input.exerciseId())
                .orElseThrow(() -> new ResourceNotFoundException("Exercício informado não foi encontrado."));

        item.updateConfiguration(
                exercise.getId(),
                input.setMode(),
                input.trainingTechnique(),
                input.cadence(),
                input.supersetGroup(),
                input.setsCount(),
                input.repsTarget(),
                input.workSeconds(),
                input.restSeconds(),
                input.intraRestSeconds(),
                input.clustersPerSet(),
                input.targetWeight(),
                input.notes(),
                now
        );
        item.updateItemRole(input.itemRole(), now);

        WorkoutItem saved = workoutItemRepository.save(item);
        return assembler.toItemView(saved, exercise);
    }

    @Transactional
    public void deleteItem(UUID authenticatedUserId, UUID splitId, UUID dayId, UUID itemId) {
        Instant now = Instant.now();
        loadOwnedSplit(authenticatedUserId, splitId);
        loadDayForSplit(splitId, dayId);
        WorkoutItem item = loadItemForDay(dayId, itemId);

        workoutItemRepository.deleteById(item.getId());

        List<WorkoutItem> remaining = workoutItemRepository.findBySplitDayIdOrderByOrderIndexAsc(dayId);
        for (int i = 0; i < remaining.size(); i++) {
            remaining.get(i).updateOrderIndex(i, now);
        }
        if (!remaining.isEmpty()) {
            workoutItemRepository.saveAll(remaining);
        }
    }

    @Transactional
    public List<WorkoutItemView> reorderItems(
            UUID authenticatedUserId,
            UUID splitId,
            UUID dayId,
            List<UUID> orderedItemIds
    ) {
        Instant now = Instant.now();
        loadOwnedSplit(authenticatedUserId, splitId);
        loadDayForSplit(splitId, dayId);

        List<WorkoutItem> existing = workoutItemRepository.findBySplitDayIdOrderByOrderIndexAsc(dayId);
        if (orderedItemIds == null || orderedItemIds.size() != existing.size()) {
            throw new BusinessRuleException(
                    "invalid-reorder-list",
                    "A lista de reordenação deve conter exatamente todos os exercícios do dia."
            );
        }

        Set<UUID> uniqueIncoming = new HashSet<>(orderedItemIds);
        if (uniqueIncoming.size() != orderedItemIds.size()) {
            throw new BusinessRuleException("invalid-reorder-list", "A lista de reordenação contém IDs duplicados.");
        }

        Map<UUID, WorkoutItem> byId = existing.stream()
                .collect(Collectors.toMap(WorkoutItem::getId, Function.identity()));

        List<WorkoutItem> reordered = new ArrayList<>(orderedItemIds.size());
        for (int idx = 0; idx < orderedItemIds.size(); idx++) {
            UUID itemId = orderedItemIds.get(idx);
            WorkoutItem item = byId.get(itemId);
            if (item == null) {
                throw new BusinessRuleException(
                        "invalid-reorder-list",
                        "Exercício " + itemId + " não pertence ao dia informado."
                );
            }
            item.updateOrderIndex(idx, now);
            reordered.add(item);
        }

        List<WorkoutItem> saved = workoutItemRepository.saveAll(reordered);
        return assembler.toItemViews(saved);
    }

    private WorkoutSplit loadOwnedSplit(UUID authenticatedUserId, UUID splitId) {
        WorkoutSplit split = splitRepository.findById(splitId)
                .orElseThrow(() -> new ResourceNotFoundException("Rotina de treino não encontrada."));
        OwnershipGuard.assertOwnedBy(split.getUserId(), authenticatedUserId);
        return split;
    }

    private SplitDay loadDayForSplit(UUID splitId, UUID dayId) {
        SplitDay day = splitDayRepository.findById(dayId)
                .orElseThrow(() -> new ResourceNotFoundException("Dia de treino não encontrado."));
        if (!day.getWorkoutSplitId().equals(splitId)) {
            throw new ResourceNotFoundException("Dia de treino não pertence à rotina informada.");
        }
        return day;
    }

    private WorkoutItem loadItemForDay(UUID dayId, UUID itemId) {
        WorkoutItem item = workoutItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Exercício do treino não encontrado."));
        if (!item.getSplitDayId().equals(dayId)) {
            throw new ResourceNotFoundException("Exercício não pertence ao dia de treino informado.");
        }
        return item;
    }

    private record PersistedDaysAndItems(List<SplitDay> days, List<WorkoutItem> items) {}

    private PersistedDaysAndItems persistDaysAndItems(UUID splitId, List<DayInput> dayInputs, Instant now) {
        validateAllExercisesExist(dayInputs);

        List<SplitDay> daysToSave = new ArrayList<>(dayInputs.size());
        List<WorkoutItem> itemsToSave = new ArrayList<>();

        for (DayInput input : dayInputs) {
            SplitDay day = SplitDay.createNew(
                    splitId,
                    input.dayOfWeek(),
                    input.name(),
                    input.restDay(),
                    input.notes(),
                    now
            );
            daysToSave.add(day);

            if (input.restDay() && input.items() != null && !input.items().isEmpty()) {
                throw new BusinessRuleException(
                        "rest-day-cannot-have-items",
                        "Dia de descanso (dia " + input.dayOfWeek() + ") não pode conter exercícios."
                );
            }
            if (!input.restDay() && input.items() != null) {
                itemsToSave.addAll(buildWorkoutItems(day.getId(), input.items(), now));
            }
        }

        List<SplitDay> savedDays = splitDayRepository.insertAllNew(daysToSave);
        List<WorkoutItem> savedItems = itemsToSave.isEmpty()
                ? List.of()
                : workoutItemRepository.insertAllNew(itemsToSave);
        return new PersistedDaysAndItems(savedDays, savedItems);
    }

    private List<WorkoutItem> buildWorkoutItems(UUID splitDayId, List<WorkoutItemInput> inputs, Instant now) {
        List<WorkoutItem> items = new ArrayList<>(inputs.size());
        for (int idx = 0; idx < inputs.size(); idx++) {
            WorkoutItemInput in = inputs.get(idx);
            WorkoutItem built = WorkoutItem.createNew(
                    splitDayId,
                    in.exerciseId(),
                    idx,
                    in.setMode(),
                    in.trainingTechnique(),
                    in.cadence(),
                    in.supersetGroup(),
                    in.setsCount(),
                    in.repsTarget(),
                    in.workSeconds(),
                    in.restSeconds(),
                    in.intraRestSeconds(),
                    in.clustersPerSet(),
                    in.targetWeight(),
                    in.notes(),
                    now
            );
            built.updateItemRole(in.itemRole(), now);
            items.add(built);
        }
        return items;
    }

    private void validateAllExercisesExist(List<DayInput> days) {
        Set<UUID> requestedIds = new HashSet<>();
        for (DayInput day : days) {
            if (day.items() != null) {
                for (WorkoutItemInput item : day.items()) {
                    requestedIds.add(item.exerciseId());
                }
            }
        }
        if (requestedIds.isEmpty()) {
            return;
        }
        Set<UUID> foundIds = exerciseRepository.findAllById(requestedIds).stream()
                .map(Exercise::getId)
                .collect(Collectors.toSet());
        for (UUID id : requestedIds) {
            if (!foundIds.contains(id)) {
                throw new ResourceNotFoundException("Exercício não encontrado no catálogo: " + id);
            }
        }
    }

    private List<DayInput> normalizeAndCompleteWeek(List<DayInput> provided) {
        Map<Integer, DayInput> byDow = new HashMap<>();
        for (DayInput day : provided) {
            if (day.dayOfWeek() < 1 || day.dayOfWeek() > 7) {
                throw new BusinessRuleException("invalid-day-of-week", "Dia da semana deve estar entre 1 e 7.");
            }
            if (byDow.put(day.dayOfWeek(), day) != null) {
                throw new BusinessRuleException("duplicate-day-of-week", "Dia da semana duplicado: " + day.dayOfWeek());
            }
        }

        List<DayInput> fullWeek = new ArrayList<>(7);
        for (int dow = 1; dow <= 7; dow++) {
            DayInput existing = byDow.get(dow);
            if (existing != null) {
                fullWeek.add(existing);
            } else {
                fullWeek.add(new DayInput(dow, "Descanso", true, null, List.of()));
            }
        }
        return fullWeek;
    }

    private static int countTrainingDays(List<DayInput> days) {
        return (int) days.stream().filter(d -> !d.restDay()).count();
    }

    private static void validateRestDaysHaveNoItems(List<DayInput> days) {
        for (DayInput input : days) {
            if (input.restDay() && input.items() != null && !input.items().isEmpty()) {
                throw new BusinessRuleException(
                        "rest-day-cannot-have-items",
                        "Dia de descanso (dia " + input.dayOfWeek() + ") não pode conter exercícios."
                );
            }
        }
    }

    private List<DayInput> buildDefaultWeekSkeleton(SplitType splitType, int daysPerWeek) {
        int clampedDays = Math.max(1, Math.min(7, daysPerWeek));
        int[] preferredSlots = switch (clampedDays) {
            case 1 -> new int[]{1};
            case 2 -> new int[]{1, 4};
            case 3 -> new int[]{1, 3, 5};
            case 4 -> new int[]{1, 2, 4, 5};
            case 5 -> new int[]{1, 2, 3, 4, 5};
            case 6 -> new int[]{1, 2, 3, 4, 5, 6};
            default -> new int[]{1, 2, 3, 4, 5, 6, 7};
        };

        String[] labels = switch (splitType) {
            case UPPER_LOWER -> new String[]{
                    "Upper A (Superiores)",
                    "Lower A (Inferiores)",
                    "Upper B (Superiores)",
                    "Lower B (Inferiores)",
                    "Upper C (Superiores)",
                    "Lower C (Inferiores)",
                    "Core e Condicionamento"
            };
            case AB -> new String[]{
                    "Treino A — Superiores",
                    "Treino B — Inferiores",
                    "Treino A2 — Superiores",
                    "Treino B2 — Inferiores",
                    "Treino A3 — Superiores",
                    "Treino B3 — Inferiores",
                    "Core e Mobilidade"
            };
            case PUSH_PULL_LEGS -> new String[]{
                    "Push (Empurrar)",
                    "Pull (Puxar)",
                    "Legs (Pernas)",
                    "Push B",
                    "Pull B",
                    "Legs B",
                    "Core e Condicionamento"
            };
            case PPLUL -> new String[]{
                    "Push (Empurrar)",
                    "Pull (Puxar)",
                    "Legs (Pernas)",
                    "Upper (Superiores)",
                    "Lower (Inferiores)",
                    "Acessórios e Core",
                    "Condicionamento"
            };
            case ABC, THREE_DAYS -> new String[]{
                    "Treino A — Peito e Tríceps",
                    "Treino B — Costas e Bíceps",
                    "Treino C — Pernas e Ombros",
                    "Treino A2",
                    "Treino B2",
                    "Treino C2",
                    "Core e Condicionamento"
            };
            case ABCD -> new String[]{
                    "Treino A — Peito e Tríceps",
                    "Treino B — Costas e Bíceps",
                    "Treino C — Pernas Completo",
                    "Treino D — Ombros e Core",
                    "Treino E — Complementar",
                    "Treino F — Complementar",
                    "Condicionamento"
            };
            case ABCDE, FIVE_DAYS -> new String[]{
                    "Treino A — Peito",
                    "Treino B — Costas",
                    "Treino C — Pernas",
                    "Treino D — Ombros",
                    "Treino E — Braços e Core",
                    "Treino F — Complementar",
                    "Treino G — Condicionamento"
            };
            case ARNOLD_SPLIT -> new String[]{
                    "Peito e Costas A",
                    "Ombros e Braços A",
                    "Pernas e Core A",
                    "Peito e Costas B",
                    "Ombros e Braços B",
                    "Pernas e Core B",
                    "Recuperação Ativa"
            };
            case TORSO_LIMBS -> new String[]{
                    "Torso A (Peito, Costas e Ombros)",
                    "Limbs A (Pernas e Braços)",
                    "Torso B (Peito, Costas e Ombros)",
                    "Limbs B (Pernas e Braços)",
                    "Torso C",
                    "Limbs C",
                    "Core e Mobilidade"
            };
            case ANTERIOR_POSTERIOR -> new String[]{
                    "Anterior A (Quadríceps, Peito e Ombros)",
                    "Posterior A (Cadeia Posterior e Costas)",
                    "Anterior B (Quadríceps, Peito e Tríceps)",
                    "Posterior B (Posteriores, Costas e Bíceps)",
                    "Anterior C",
                    "Posterior C",
                    "Core e Mobilidade"
            };
            case HLM -> new String[]{
                    "Heavy (Pesado — Força)",
                    "Light (Leve — Técnica e Recuperação)",
                    "Medium (Moderado — Volume)",
                    "Acessórios e Core",
                    "Condicionamento",
                    "Mobilidade",
                    "Recuperação Ativa"
            };
            case SPECIALIZATION -> new String[]{
                    "Especialização A — Grupo Prioritário",
                    "Manutenção — Restante do Corpo A",
                    "Especialização B — Grupo Prioritário",
                    "Manutenção — Restante do Corpo B",
                    "Especialização C — Volume e Detalhes",
                    "Manutenção — Complementar",
                    "Core e Mobilidade"
            };
            case FULL_BODY -> new String[]{
                    "Full Body A",
                    "Full Body B",
                    "Full Body C",
                    "Full Body D",
                    "Full Body E",
                    "Full Body F",
                    "Full Body G"
            };
            case CUSTOM -> new String[]{
                    "Treino A",
                    "Treino B",
                    "Treino C",
                    "Treino D",
                    "Treino E",
                    "Treino F",
                    "Treino G"
            };
        };

        Map<Integer, String> trainingDayNames = new LinkedHashMap<>();
        for (int i = 0; i < clampedDays; i++) {
            int dow = splitType == SplitType.CUSTOM ? (i + 1) : preferredSlots[i];
            trainingDayNames.put(dow, labels[i]);
        }

        List<DayInput> week = new ArrayList<>(7);
        for (int dow = 1; dow <= 7; dow++) {
            String dayName = trainingDayNames.get(dow);
            if (dayName != null) {
                week.add(new DayInput(dow, dayName, false, null, List.of()));
            } else {
                week.add(new DayInput(dow, "Descanso", true, null, List.of()));
            }
        }
        return week;
    }

    private String buildCopyName(String originalName) {
        String suffix = " (Cópia)";
        if (originalName.length() + suffix.length() <= 120) {
            return originalName + suffix;
        }
        return originalName.substring(0, 120 - suffix.length()) + suffix;
    }

    public record CreateSplitCommand(
            String name,
            String description,
            SplitType splitType,
            int daysPerWeek,
            boolean activate,
            boolean generatedByLocalAi,
            String aiRationale,
            List<DayInput> days
    ) {
    }

    public record UpdateSplitCommand(
            String name,
            String description,
            SplitType splitType,
            int daysPerWeek,
            List<DayInput> days
    ) {
    }

    public record UpsertDayCommand(
            String name,
            boolean restDay,
            String notes
    ) {
    }

    public record DayInput(
            int dayOfWeek,
            String name,
            boolean restDay,
            String notes,
            List<WorkoutItemInput> items
    ) {
    }

    public record WorkoutItemInput(
            UUID exerciseId,
            SetMode setMode,
            TrainingTechnique trainingTechnique,
            WorkoutItemRole itemRole,
            String cadence,
            String supersetGroup,
            int setsCount,
            String repsTarget,
            Integer workSeconds,
            int restSeconds,
            Integer intraRestSeconds,
            Integer clustersPerSet,
            BigDecimal targetWeight,
            String notes
    ) {
        public WorkoutItemInput(
                UUID exerciseId,
                SetMode setMode,
                TrainingTechnique trainingTechnique,
                String cadence,
                String supersetGroup,
                int setsCount,
                String repsTarget,
                Integer workSeconds,
                int restSeconds,
                Integer intraRestSeconds,
                Integer clustersPerSet,
                BigDecimal targetWeight,
                String notes
        ) {
            this(
                    exerciseId,
                    setMode,
                    trainingTechnique,
                    WorkoutItemRole.resolve(null, notes),
                    cadence,
                    supersetGroup,
                    setsCount,
                    repsTarget,
                    workSeconds,
                    restSeconds,
                    intraRestSeconds,
                    clustersPerSet,
                    targetWeight,
                    notes
            );
        }

        public WorkoutItemInput(
                UUID exerciseId,
                SetMode setMode,
                int setsCount,
                String repsTarget,
                Integer workSeconds,
                int restSeconds,
                Integer intraRestSeconds,
                Integer clustersPerSet,
                BigDecimal targetWeight,
                String notes
        ) {
            this(
                    exerciseId,
                    setMode,
                    TrainingTechnique.STRAIGHT_SETS,
                    WorkoutItemRole.resolve(null, notes),
                    null,
                    null,
                    setsCount,
                    repsTarget,
                    workSeconds,
                    restSeconds,
                    intraRestSeconds,
                    clustersPerSet,
                    targetWeight,
                    notes
            );
        }
    }
}
