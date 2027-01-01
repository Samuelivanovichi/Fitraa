package com.fitraa.application.share;

import com.fitraa.application.calendar.AnnualCalendarService;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.application.routine.WorkoutItemView;
import com.fitraa.application.routine.WorkoutSplitDetailView;
import com.fitraa.application.routine.WorkoutSplitService;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.SharedSplitSnapshot;
import com.fitraa.domain.model.SharedWorkout;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WorkoutItem;
import com.fitraa.domain.model.WorkoutSplit;
import com.fitraa.domain.repository.ExerciseRepository;
import com.fitraa.domain.repository.SharedWorkoutRepository;
import com.fitraa.domain.repository.SplitDayRepository;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.domain.repository.WorkoutItemRepository;
import com.fitraa.domain.repository.WorkoutSplitRepository;
import com.fitraa.domain.security.OwnershipGuard;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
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
public class ShareWorkoutService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final SharedWorkoutRepository sharedWorkoutRepository;
    private final WorkoutSplitRepository workoutSplitRepository;
    private final SplitDayRepository splitDayRepository;
    private final WorkoutItemRepository workoutItemRepository;
    private final ExerciseRepository exerciseRepository;
    private final UserRepository userRepository;
    private final MediaStoragePort mediaStoragePort;
    private final WorkoutSplitService workoutSplitService;
    private final AnnualCalendarService annualCalendarService;

    public ShareWorkoutService(
            SharedWorkoutRepository sharedWorkoutRepository,
            WorkoutSplitRepository workoutSplitRepository,
            SplitDayRepository splitDayRepository,
            WorkoutItemRepository workoutItemRepository,
            ExerciseRepository exerciseRepository,
            UserRepository userRepository,
            MediaStoragePort mediaStoragePort,
            WorkoutSplitService workoutSplitService,
            AnnualCalendarService annualCalendarService
    ) {
        this.sharedWorkoutRepository = sharedWorkoutRepository;
        this.workoutSplitRepository = workoutSplitRepository;
        this.splitDayRepository = splitDayRepository;
        this.workoutItemRepository = workoutItemRepository;
        this.exerciseRepository = exerciseRepository;
        this.userRepository = userRepository;
        this.mediaStoragePort = mediaStoragePort;
        this.workoutSplitService = workoutSplitService;
        this.annualCalendarService = annualCalendarService;
    }

    @Transactional
    public SharedWorkoutDetailView createShare(UUID authenticatedUserId, UUID splitId) {
        WorkoutSplit split = workoutSplitRepository.findById(splitId)
                .orElseThrow(() -> new ResourceNotFoundException("Rotina de treino não encontrada."));
        OwnershipGuard.assertOwnedBy(split.getUserId(), authenticatedUserId);

        User creator = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        List<SplitDay> days = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(split.getId());
        List<UUID> dayIds = days.stream().map(SplitDay::getId).toList();
        List<WorkoutItem> allItems = dayIds.isEmpty()
                ? List.of()
                : workoutItemRepository.findBySplitDayIdInOrderByOrderIndexAsc(dayIds);

        Map<UUID, List<WorkoutItem>> itemsByDayId = new LinkedHashMap<>();
        for (WorkoutItem item : allItems) {
            itemsByDayId.computeIfAbsent(item.getSplitDayId(), k -> new ArrayList<>()).add(item);
        }

        List<SharedSplitSnapshot.SharedDaySnapshot> daySnapshots = days.stream()
                .map(day -> new SharedSplitSnapshot.SharedDaySnapshot(
                        day.getDayOfWeek(),
                        day.getName(),
                        day.isRestDay(),
                        day.getNotes(),
                        itemsByDayId.getOrDefault(day.getId(), List.of()).stream()
                                .map(item -> new SharedSplitSnapshot.SharedItemSnapshot(
                                        item.getExerciseId(),
                                        item.getOrderIndex(),
                                        item.getSetMode(),
                                        item.getTrainingTechnique(),
                                        item.getCadence(),
                                        item.getSupersetGroup(),
                                        item.getSetsCount(),
                                        item.getRepsTarget(),
                                        item.getWorkSeconds(),
                                        item.getRestSeconds(),
                                        item.getIntraRestSeconds(),
                                        item.getClustersPerSet(),
                                        item.getTargetWeight(),
                                        item.getNotes()
                                ))
                                .toList()
                ))
                .toList();

        SharedSplitSnapshot snapshot = new SharedSplitSnapshot(
                split.getName(),
                split.getDescription(),
                split.getSplitType(),
                split.getDaysPerWeek(),
                daySnapshots
        );

        String shareCode = generateUniqueCode();
        SharedWorkout shared = SharedWorkout.createNew(
                shareCode,
                authenticatedUserId,
                split.getId(),
                creator.getFullName(),
                split.getName(),
                split.getSplitType(),
                split.getDaysPerWeek(),
                snapshot,
                Instant.now()
        );

        SharedWorkout saved = sharedWorkoutRepository.save(shared);
        return toDetailView(saved);
    }

    @Transactional(readOnly = true)
    public SharedWorkoutDetailView getByCode(String rawCode) {
        SharedWorkout shared = findActiveShareOrThrow(rawCode);
        return toDetailView(shared);
    }

    @Transactional
    public WorkoutSplitDetailView importByCode(
            UUID authenticatedUserId,
            String rawCode,
            ImportSharedWorkoutCommand command
    ) {
        SharedWorkout shared = findActiveShareOrThrow(rawCode);
        SharedSplitSnapshot snapshot = shared.getSplitSnapshot();

        String rawName = (command != null && command.customName() != null && !command.customName().isBlank())
                ? command.customName().trim()
                : shared.getSplitName();
        String resolvedName = rawName.length() > 120 ? rawName.substring(0, 120).trim() : rawName;
        boolean activate = command != null && command.activate();

        List<SharedSplitSnapshot.SharedDaySnapshot> snapshotDays = snapshot.days() != null ? snapshot.days() : List.of();
        List<WorkoutSplitService.DayInput> dayInputs = snapshotDays.stream()
                .map(day -> {
                    List<SharedSplitSnapshot.SharedItemSnapshot> dayItems = day.items() != null ? day.items() : List.of();
                    return new WorkoutSplitService.DayInput(
                            day.dayOfWeek(),
                            day.name(),
                            day.restDay(),
                            day.notes(),
                            day.restDay()
                                    ? List.of()
                                    : dayItems.stream()
                                            .filter(item -> item.exerciseId() != null)
                                            .map(item -> new WorkoutSplitService.WorkoutItemInput(
                                                    item.exerciseId(),
                                                    item.setMode() != null ? item.setMode() : com.fitraa.domain.model.SetMode.STANDARD,
                                                    item.trainingTechnique() != null
                                                            ? item.trainingTechnique()
                                                            : TrainingTechnique.STRAIGHT_SETS,
                                                    item.cadence(),
                                                    item.supersetGroup(),
                                                    Math.max(1, item.setsCount()),
                                                    item.repsTarget() != null && !item.repsTarget().isBlank() ? item.repsTarget() : "8-12",
                                                    item.workSeconds(),
                                                    Math.max(15, item.restSeconds()),
                                                    item.intraRestSeconds(),
                                                    item.clustersPerSet(),
                                                    item.targetWeight(),
                                                    item.notes()
                                            ))
                                            .toList()
                    );
                })
                .toList();

        WorkoutSplitService.CreateSplitCommand createCommand = new WorkoutSplitService.CreateSplitCommand(
                resolvedName,
                snapshot.description(),
                snapshot.splitType(),
                snapshot.daysPerWeek(),
                activate,
                false,
                null,
                dayInputs
        );

        WorkoutSplitDetailView importedSplit = workoutSplitService.createSplit(authenticatedUserId, createCommand);

        shared.incrementImportCount();
        sharedWorkoutRepository.save(shared);

        if (activate) {
            int currentYear = LocalDate.now().getYear();
            int year = (command != null && command.calendarYear() != null)
                    ? command.calendarYear()
                    : currentYear;
            // createSplit(activate=true) already synced currentYear; only sync if importing for a different year
            if (year != currentYear) {
                annualCalendarService.generateAnnualCalendar(
                        authenticatedUserId,
                        year,
                        importedSplit.id()
                );
            }
        }

        return importedSplit;
    }

    @Transactional(readOnly = true)
    public List<SharedWorkoutSummaryView> listMyShares(UUID authenticatedUserId) {
        return sharedWorkoutRepository.findAllByCreatorUserIdOrderByCreatedAtDesc(authenticatedUserId)
                .stream()
                .filter(s -> s.getSourceSplitId() != null)
                .map(s -> new SharedWorkoutSummaryView(
                        s.getId(),
                        s.getShareCode(),
                        s.getSourceSplitId(),
                        s.getCreatorDisplayName(),
                        s.getSplitName(),
                        s.getSplitType(),
                        s.getDaysPerWeek(),
                        s.getImportCount(),
                        s.isActive(),
                        s.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    public void deleteShare(UUID authenticatedUserId, UUID shareId) {
        SharedWorkout shared = sharedWorkoutRepository.findById(shareId)
                .orElseThrow(() -> new ResourceNotFoundException("Treino compartilhado não encontrado."));
        OwnershipGuard.assertOwnedBy(shared.getCreatorUserId(), authenticatedUserId);
        sharedWorkoutRepository.deleteById(shared.getId());
    }

    private SharedWorkout findActiveShareOrThrow(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new ResourceNotFoundException("Código de compartilhamento não encontrado.");
        }
        String normalized = SharedWorkout.normalizeCode(rawCode);
        return sharedWorkoutRepository.findByShareCode(normalized)
                .filter(SharedWorkout::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Treino compartilhado não encontrado para o código: " + normalized));
    }

    private SharedWorkoutDetailView toDetailView(SharedWorkout shared) {
        SharedSplitSnapshot snapshot = shared.getSplitSnapshot();

        Set<UUID> exerciseIds = new HashSet<>();
        for (SharedSplitSnapshot.SharedDaySnapshot day : snapshot.days()) {
            for (SharedSplitSnapshot.SharedItemSnapshot item : day.items()) {
                if (item.exerciseId() != null) {
                    exerciseIds.add(item.exerciseId());
                }
            }
        }

        Map<UUID, Exercise> exercisesById = exerciseIds.isEmpty()
                ? Map.of()
                : exerciseRepository.findAllById(exerciseIds).stream()
                        .collect(Collectors.toMap(Exercise::getId, Function.identity()));

        List<SharedWorkoutDetailView.SharedDayView> dayViews = snapshot.days().stream()
                .map(day -> new SharedWorkoutDetailView.SharedDayView(
                        day.dayOfWeek(),
                        day.name(),
                        day.restDay(),
                        day.notes(),
                        day.items().stream()
                                .map(item -> toItemView(item, exercisesById.get(item.exerciseId())))
                                .toList()
                ))
                .toList();

        return new SharedWorkoutDetailView(
                shared.getId(),
                shared.getShareCode(),
                shared.getCreatorDisplayName(),
                shared.getSplitName(),
                snapshot.description(),
                shared.getSplitType(),
                shared.getDaysPerWeek(),
                shared.getImportCount(),
                shared.getCreatedAt(),
                dayViews
        );
    }

    private SharedWorkoutDetailView.SharedItemView toItemView(
            SharedSplitSnapshot.SharedItemSnapshot item,
            Exercise exercise
    ) {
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

        return new SharedWorkoutDetailView.SharedItemView(
                item.exerciseId(),
                item.orderIndex(),
                item.setMode(),
                item.trainingTechnique() != null ? item.trainingTechnique() : TrainingTechnique.STRAIGHT_SETS,
                item.cadence(),
                item.supersetGroup(),
                item.setsCount(),
                item.repsTarget(),
                item.workSeconds(),
                item.restSeconds(),
                item.intraRestSeconds(),
                item.clustersPerSet(),
                item.targetWeight(),
                item.notes(),
                snapshot
        );
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = "FIT-" + randomSegment(4) + "-" + randomSegment(4);
            if (!sharedWorkoutRepository.existsByShareCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate unique share code after 10 attempts");
    }

    private static String randomSegment(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            int idx = SECURE_RANDOM.nextInt(CODE_ALPHABET.length());
            sb.append(CODE_ALPHABET.charAt(idx));
        }
        return sb.toString();
    }
}
