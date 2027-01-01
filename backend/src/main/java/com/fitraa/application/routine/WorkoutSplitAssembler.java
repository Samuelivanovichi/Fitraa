package com.fitraa.application.routine;

import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.WorkoutItem;
import com.fitraa.domain.model.WorkoutSplit;
import com.fitraa.domain.repository.ExerciseRepository;
import com.fitraa.domain.repository.SplitDayRepository;
import com.fitraa.domain.repository.WorkoutItemRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class WorkoutSplitAssembler {

    private final SplitDayRepository splitDayRepository;
    private final WorkoutItemRepository workoutItemRepository;
    private final ExerciseRepository exerciseRepository;
    private final MediaStoragePort mediaStoragePort;

    public WorkoutSplitAssembler(
            SplitDayRepository splitDayRepository,
            WorkoutItemRepository workoutItemRepository,
            ExerciseRepository exerciseRepository,
            MediaStoragePort mediaStoragePort
    ) {
        this.splitDayRepository = splitDayRepository;
        this.workoutItemRepository = workoutItemRepository;
        this.exerciseRepository = exerciseRepository;
        this.mediaStoragePort = mediaStoragePort;
    }

    public WorkoutSplitDetailView toDetailView(WorkoutSplit split) {
        List<SplitDay> days = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(split.getId());
        List<UUID> dayIds = days.stream().map(SplitDay::getId).toList();
        List<WorkoutItem> allItems = workoutItemRepository.findBySplitDayIdInOrderByOrderIndexAsc(dayIds);
        return toDetailView(split, days, allItems);
    }

    public WorkoutSplitDetailView toDetailView(
            WorkoutSplit split,
            List<SplitDay> days,
            List<WorkoutItem> allItems
    ) {
        Map<UUID, List<WorkoutItem>> itemsByDayId = new LinkedHashMap<>();
        for (WorkoutItem item : allItems) {
            itemsByDayId.computeIfAbsent(item.getSplitDayId(), k -> new ArrayList<>()).add(item);
        }

        Map<UUID, Exercise> exercisesById = loadExercisesMap(allItems);

        List<SplitDayView> dayViews = days.stream()
                .map(day -> toDayView(day, itemsByDayId.getOrDefault(day.getId(), List.of()), exercisesById))
                .toList();

        return new WorkoutSplitDetailView(
                split.getId(),
                split.getName(),
                split.getDescription(),
                split.getSplitType(),
                split.getDaysPerWeek(),
                split.isActive(),
                split.isGeneratedByLocalAi(),
                split.getAiRationale(),
                split.getCreatedAt(),
                split.getUpdatedAt(),
                dayViews
        );
    }

    public List<WorkoutItemView> toItemViews(List<WorkoutItem> items) {
        Map<UUID, Exercise> exercisesById = loadExercisesMap(items);
        return items.stream()
                .map(item -> toItemView(item, exercisesById.get(item.getExerciseId())))
                .toList();
    }

    public WorkoutItemView toItemView(WorkoutItem item, Exercise exercise) {
        WorkoutItemView.ExerciseSnapshot snapshot = exercise == null
                ? null
                : new WorkoutItemView.ExerciseSnapshot(
                        exercise.getId(),
                        exercise.getExternalId(),
                        exercise.getNameEn(),
                        exercise.getNamePt(),
                        exercise.getNameEs(),
                        exercise.getBodyPart(),
                        exercise.getTargetMuscle(),
                        exercise.getSecondaryMuscles(),
                        exercise.getEquipment(),
                        exercise.getInstructionsPt(),
                        exercise.getInstructionsEn(),
                        exercise.getInstructionsEs(),
                        exercise.getExplanationPt(),
                        exercise.getExplanationEn(),
                        exercise.getExplanationEs(),
                        exercise.getPurposePt(),
                        exercise.getPurposeEn(),
                        exercise.getPurposeEs(),
                        exercise.resolveMediaUrl(mediaStoragePort::resolveUrl)
                );

        return new WorkoutItemView(
                item.getId(),
                item.getSplitDayId(),
                item.getExerciseId(),
                item.getOrderIndex(),
                item.getSetMode(),
                item.getTrainingTechnique(),
                item.getItemRole(),
                item.getCadence(),
                item.getSupersetGroup(),
                item.getSetsCount(),
                item.getRepsTarget(),
                item.getWorkSeconds(),
                item.getRestSeconds(),
                item.getIntraRestSeconds(),
                item.getClustersPerSet(),
                item.getTargetWeight(),
                item.getNotes(),
                snapshot
        );
    }

    private SplitDayView toDayView(SplitDay day, List<WorkoutItem> items, Map<UUID, Exercise> exercisesById) {
        List<WorkoutItemView> itemViews = items.stream()
                .map(item -> toItemView(item, exercisesById.get(item.getExerciseId())))
                .toList();
        return new SplitDayView(
                day.getId(),
                day.getDayOfWeek(),
                day.getName(),
                day.isRestDay(),
                day.getNotes(),
                itemViews
        );
    }

    private Map<UUID, Exercise> loadExercisesMap(List<WorkoutItem> items) {
        Set<UUID> exerciseIds = items.stream().map(WorkoutItem::getExerciseId).collect(Collectors.toSet());
        if (exerciseIds.isEmpty()) {
            return Map.of();
        }
        return exerciseRepository.findAllById(exerciseIds).stream()
                .collect(Collectors.toMap(Exercise::getId, Function.identity()));
    }
}
