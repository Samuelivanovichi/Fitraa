package com.fitraa.application.social;

import com.fitraa.application.auth.port.EmailSenderPort;
import com.fitraa.application.calendar.AnnualCalendarService;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.application.progress.UserProgressService;
import com.fitraa.application.progress.UserProgressService.StreakResult;
import com.fitraa.application.user.UserAvatarService;
import com.fitraa.domain.calendar.BrazilianHolidayCalendar;
import com.fitraa.domain.calendar.BrazilianHolidayCalendar.BrazilianHoliday;
import com.fitraa.domain.calendar.WeeklyHolidayScheduler.ScheduledDayAssignment;
import com.fitraa.domain.exception.BadRequestException;
import com.fitraa.domain.exception.BusinessRuleException;
import com.fitraa.domain.exception.ConflictException;
import com.fitraa.domain.exception.ForbiddenOperationException;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.model.CustomWorkoutItemSpec;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.TrainingLog;
import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.model.TrainingSessionMode;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.WorkoutItem;
import com.fitraa.domain.model.WorkoutSetLog;
import com.fitraa.domain.model.WorkoutSplit;
import com.fitraa.domain.moderation.ContentModerationEngine;
import com.fitraa.domain.repository.ExerciseRepository;
import com.fitraa.domain.repository.SplitDayRepository;
import com.fitraa.domain.repository.TrainingLogRepository;
import com.fitraa.domain.repository.WorkoutItemRepository;
import com.fitraa.domain.repository.WorkoutSetLogRepository;
import com.fitraa.domain.repository.WorkoutSplitRepository;
import com.fitraa.infrastructure.persistence.entity.FriendshipJpaEntity;
import com.fitraa.infrastructure.persistence.entity.JointWorkoutInviteJpaEntity;
import com.fitraa.infrastructure.persistence.entity.SocialModerationTicketJpaEntity;
import com.fitraa.infrastructure.persistence.entity.UserJpaEntity;
import com.fitraa.infrastructure.persistence.entity.WorkoutPostCommentJpaEntity;
import com.fitraa.infrastructure.persistence.entity.WorkoutPostJpaEntity;
import com.fitraa.infrastructure.persistence.entity.WorkoutPostReactionJpaEntity;
import com.fitraa.infrastructure.persistence.repository.FriendshipJpaRepository;
import com.fitraa.infrastructure.persistence.repository.JointWorkoutInviteJpaRepository;
import com.fitraa.infrastructure.persistence.repository.SocialModerationTicketJpaRepository;
import com.fitraa.infrastructure.persistence.repository.UserJpaRepository;
import com.fitraa.infrastructure.persistence.repository.WorkoutPostCommentJpaRepository;
import com.fitraa.infrastructure.persistence.repository.WorkoutPostJpaRepository;
import com.fitraa.infrastructure.persistence.repository.WorkoutPostReactionJpaRepository;
import com.fitraa.infrastructure.security.SignedMediaUrlService;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class SocialService {

    private static final Set<String> VALID_JOINT_MODES = Set.of("SENDER_WORKOUT", "RECEIVER_WORKOUT", "HYBRID");
    private static final Set<String> VALID_POST_TYPES = Set.of("STORY", "FEED");
    private static final Set<String> VALID_EMOJIS = Set.of(
            "FIRE", "MUSCLE", "ROCKET", "TROPHY", "SHOCK", "CROWN", "CLAP", "HEART"
    );
    private static final Set<String> VALID_REPORT_REASONS = Set.of(
            "SEXUAL_CONTENT", "VIOLENCE_AGGRESSION", "HARASSMENT_HATE", "OBSCENE_TEXT", "SPAM_SCAM", "OTHER"
    );
    private static final Duration STORY_TTL = Duration.ofHours(24);
    private static final Duration FEED_TTL = Duration.ofDays(7);
    private static final int MAX_FEED_POSTS = 40;

    private final FriendshipJpaRepository friendshipRepository;
    private final JointWorkoutInviteJpaRepository jointInviteRepository;
    private final WorkoutPostJpaRepository postRepository;
    private final WorkoutPostReactionJpaRepository reactionRepository;
    private final WorkoutPostCommentJpaRepository commentRepository;
    private final SocialModerationTicketJpaRepository moderationTicketRepository;
    private final UserJpaRepository userJpaRepository;
    private final TrainingLogRepository trainingLogRepository;
    private final WorkoutSetLogRepository workoutSetLogRepository;
    private final WorkoutSplitRepository splitRepository;
    private final SplitDayRepository splitDayRepository;
    private final WorkoutItemRepository workoutItemRepository;
    private final ExerciseRepository exerciseRepository;
    private final MediaStoragePort mediaStoragePort;
    private final EmailSenderPort emailSenderPort;
    private final SignedMediaUrlService signedMediaUrlService;

    public SocialService(
            FriendshipJpaRepository friendshipRepository,
            JointWorkoutInviteJpaRepository jointInviteRepository,
            WorkoutPostJpaRepository postRepository,
            WorkoutPostReactionJpaRepository reactionRepository,
            WorkoutPostCommentJpaRepository commentRepository,
            SocialModerationTicketJpaRepository moderationTicketRepository,
            UserJpaRepository userJpaRepository,
            TrainingLogRepository trainingLogRepository,
            WorkoutSetLogRepository workoutSetLogRepository,
            WorkoutSplitRepository splitRepository,
            SplitDayRepository splitDayRepository,
            WorkoutItemRepository workoutItemRepository,
            ExerciseRepository exerciseRepository,
            MediaStoragePort mediaStoragePort,
            EmailSenderPort emailSenderPort,
            SignedMediaUrlService signedMediaUrlService
    ) {
        this.friendshipRepository = friendshipRepository;
        this.jointInviteRepository = jointInviteRepository;
        this.postRepository = postRepository;
        this.reactionRepository = reactionRepository;
        this.commentRepository = commentRepository;
        this.moderationTicketRepository = moderationTicketRepository;
        this.userJpaRepository = userJpaRepository;
        this.trainingLogRepository = trainingLogRepository;
        this.workoutSetLogRepository = workoutSetLogRepository;
        this.splitRepository = splitRepository;
        this.splitDayRepository = splitDayRepository;
        this.workoutItemRepository = workoutItemRepository;
        this.exerciseRepository = exerciseRepository;
        this.mediaStoragePort = mediaStoragePort;
        this.emailSenderPort = emailSenderPort;
        this.signedMediaUrlService = signedMediaUrlService;
    }

    @Transactional(readOnly = true)
    public SocialOverviewView getOverview(UUID meId) {
        LocalDate today = LocalDate.now();
        Instant now = Instant.now();

        List<FriendshipJpaEntity> allFriendships = friendshipRepository.findAllInvolving(meId);
        List<FriendshipJpaEntity> accepted = new ArrayList<>();
        List<FriendshipJpaEntity> incoming = new ArrayList<>();
        List<FriendshipJpaEntity> outgoing = new ArrayList<>();

        Set<UUID> relatedUserIds = new LinkedHashSet<>();
        relatedUserIds.add(meId);

        for (FriendshipJpaEntity f : allFriendships) {
            relatedUserIds.add(f.getRequesterId());
            relatedUserIds.add(f.getAddresseeId());
            if ("ACCEPTED".equals(f.getStatus())) {
                accepted.add(f);
            } else if ("PENDING".equals(f.getStatus())) {
                if (f.getAddresseeId().equals(meId)) {
                    incoming.add(f);
                } else {
                    outgoing.add(f);
                }
            }
        }

        List<JointWorkoutInviteJpaEntity> recentInvites = jointInviteRepository.findRecentInvolving(meId, today.minusDays(7));
        for (JointWorkoutInviteJpaEntity inv : recentInvites) {
            relatedUserIds.add(inv.getSenderId());
            relatedUserIds.add(inv.getReceiverId());
        }

        Map<UUID, UserJpaEntity> usersById = userJpaRepository.findAllById(relatedUserIds).stream()
                .collect(Collectors.toMap(UserJpaEntity::getId, Function.identity()));

        // Circle = me + accepted friends
        Set<UUID> circleIds = new LinkedHashSet<>();
        circleIds.add(meId);
        Map<UUID, Integer> sharedStreakByFriendId = new HashMap<>();
        for (FriendshipJpaEntity f : accepted) {
            UUID friendId = f.otherUserId(meId);
            circleIds.add(friendId);
            sharedStreakByFriendId.put(friendId, f.getSharedStreakDays());
        }

        // Compute streaks & 28-day metrics per circle member
        LocalDate since120 = today.minusDays(120);
        LocalDate since28 = today.minusDays(27);
        LocalDate since60 = today.minusDays(60);

        Map<UUID, MemberStats> statsByUser = new HashMap<>();
        Map<UUID, List<WorkoutSetLog>> setsByUser = new HashMap<>();
        Map<UUID, Map<UUID, LocalDate>> logDateByUserAndLogId = new HashMap<>();

        // Batch-load training logs & sets for ALL circle members in 2 single SQL queries (eliminates 2*N N+1 queries!)
        List<TrainingLog> circleLogs = trainingLogRepository.findByUserIdInAndDateRange(circleIds, since120, today);
        Map<UUID, List<TrainingLog>> logsByUser = new HashMap<>();
        Map<UUID, UUID> ownerByLogId = new HashMap<>(circleLogs.size() * 2);
        for (TrainingLog log : circleLogs) {
            logsByUser.computeIfAbsent(log.getUserId(), k -> new ArrayList<>()).add(log);
            ownerByLogId.put(log.getId(), log.getUserId());
        }

        // Bounded 60-day window query (prevents unbounded all-time history DoS and accelerates Social overview!)
        List<WorkoutSetLog> circleSets = workoutSetLogRepository.findAllByUserIdInSinceOrdered(circleIds, since60);
        Map<UUID, List<WorkoutSetLog>> setsGroupedByUser = new HashMap<>();
        for (WorkoutSetLog s : circleSets) {
            UUID owner = ownerByLogId.get(s.getTrainingLogId());
            if (owner != null) {
                setsGroupedByUser.computeIfAbsent(owner, k -> new ArrayList<>()).add(s);
            }
        }

        for (UUID uid : circleIds) {
            List<TrainingLog> logs = logsByUser.getOrDefault(uid, List.of());
            StreakResult streak = UserProgressService.calculateStreaks(logs, today);
            boolean trainedToday = false;
            LocalDate lastTrained = null;
            int completed28 = 0;
            Map<UUID, LocalDate> logDates = new HashMap<>();

            for (TrainingLog log : logs) {
                logDates.put(log.getId(), log.getScheduledDate());
                if (log.getStatus() == TrainingLogStatus.COMPLETED) {
                    if (log.getScheduledDate().equals(today)) {
                        trainedToday = true;
                    }
                    if (lastTrained == null || log.getScheduledDate().isAfter(lastTrained)) {
                        lastTrained = log.getScheduledDate();
                    }
                    if (!log.getScheduledDate().isBefore(since28)) {
                        completed28++;
                    }
                }
            }

            List<WorkoutSetLog> allSets = setsGroupedByUser.getOrDefault(uid, List.of());
            setsByUser.put(uid, allSets);
            logDateByUserAndLogId.put(uid, logDates);

            BigDecimal volume28 = BigDecimal.ZERO;
            BigDecimal bestLoad28 = BigDecimal.ZERO;
            int sets28 = 0;
            for (WorkoutSetLog s : allSets) {
                LocalDate d = logDates.get(s.getTrainingLogId());
                if (d == null || d.isBefore(since28)) {
                    continue;
                }
                sets28++;
                if (s.getWeightUsed() != null) {
                    if (s.getWeightUsed().compareTo(bestLoad28) > 0) {
                        bestLoad28 = s.getWeightUsed();
                    }
                    int reps = s.getRepsCompleted() != null ? s.getRepsCompleted() : 0;
                    if (reps > 0) {
                        volume28 = volume28.add(s.getWeightUsed().multiply(BigDecimal.valueOf(reps)));
                    }
                }
            }

            statsByUser.put(uid, new MemberStats(
                    streak.currentStreakDays(),
                    trainedToday,
                    lastTrained,
                    completed28,
                    sets28,
                    volume28.setScale(1, RoundingMode.HALF_UP),
                    bestLoad28.setScale(1, RoundingMode.HALF_UP)
            ));
        }

        MemberStats myStats = statsByUser.getOrDefault(meId, MemberStats.empty());
        UserJpaEntity meEntity = usersById.get(meId);
        String myFriendCode = ensureFriendCode(meEntity);

        List<FriendSummaryView> friendViews = accepted.stream()
                .map(f -> {
                    UUID fid = f.otherUserId(meId);
                    UserJpaEntity u = usersById.get(fid);
                    MemberStats st = statsByUser.getOrDefault(fid, MemberStats.empty());
                    return new FriendSummaryView(
                            f.getId(),
                            fid,
                            u != null ? u.getFullName() : "Atleta",
                            ensureFriendCode(u),
                            resolveAvatar(u),
                            st.streakDays(),
                            f.getSharedStreakDays(),
                            st.trainedToday(),
                            st.lastTrainedDate()
                    );
                })
                .sorted(Comparator.comparingInt(FriendSummaryView::sharedStreakDays).reversed()
                        .thenComparingInt(FriendSummaryView::streakDays).reversed())
                .toList();

        List<FriendRequestView> incomingViews = incoming.stream()
                .map(f -> toRequestView(f, f.getRequesterId(), usersById.get(f.getRequesterId()), true))
                .toList();

        List<FriendRequestView> outgoingViews = outgoing.stream()
                .map(f -> toRequestView(f, f.getAddresseeId(), usersById.get(f.getAddresseeId()), false))
                .toList();

        List<JointInviteView> inviteViews = recentInvites.stream()
                .map(inv -> {
                    UserJpaEntity s = usersById.get(inv.getSenderId());
                    UserJpaEntity r = usersById.get(inv.getReceiverId());
                    return new JointInviteView(
                            inv.getId(),
                            inv.getSenderId(),
                            s != null ? s.getFullName() : "Atleta",
                            resolveAvatar(s),
                            inv.getReceiverId(),
                            r != null ? r.getFullName() : "Atleta",
                            resolveAvatar(r),
                            inv.getScheduledDate(),
                            inv.getMode(),
                            inv.getStatus(),
                            inv.getWorkoutTitle(),
                            inv.getNote(),
                            inv.getReceiverId().equals(meId),
                            inv.getCreatedAt()
                    );
                })
                .toList();

        // Stories (strictly active <= 24h) & Feed posts (active 7 days), excluding posts reported & hidden by me
        Instant storyCutoff = now.minus(STORY_TTL);
        Set<UUID> hiddenPostIds = new HashSet<>(moderationTicketRepository.findHiddenPostIdsForReporter(meId));
        List<WorkoutPostJpaEntity> storyEntities = postRepository.findActiveStories(circleIds, now, storyCutoff).stream()
                .filter(p -> !hiddenPostIds.contains(p.getId()))
                .toList();
        List<WorkoutPostJpaEntity> feedEntities = postRepository.findActiveFeedPosts(circleIds, now).stream()
                .filter(p -> !hiddenPostIds.contains(p.getId()))
                .limit(MAX_FEED_POSTS)
                .toList();

        List<UUID> allPostIds = new ArrayList<>();
        storyEntities.forEach(p -> allPostIds.add(p.getId()));
        feedEntities.forEach(p -> allPostIds.add(p.getId()));

        Map<UUID, List<WorkoutPostReactionJpaEntity>> reactionsByPost = allPostIds.isEmpty()
                ? Map.of()
                : reactionRepository.findByPostIdIn(allPostIds).stream()
                        .collect(Collectors.groupingBy(WorkoutPostReactionJpaEntity::getPostId));
        Map<UUID, Integer> commentCountsByPost = loadCommentCounts(allPostIds);

        List<WorkoutPostView> stories = storyEntities.stream()
                .map(p -> toPostView(
                        p,
                        usersById.get(p.getUserId()),
                        reactionsByPost.getOrDefault(p.getId(), List.of()),
                        commentCountsByPost.getOrDefault(p.getId(), 0),
                        meId
                ))
                .toList();
        List<WorkoutPostView> feedPosts = feedEntities.stream()
                .map(p -> toPostView(
                        p,
                        usersById.get(p.getUserId()),
                        reactionsByPost.getOrDefault(p.getId(), List.of()),
                        commentCountsByPost.getOrDefault(p.getId(), 0),
                        meId
                ))
                .toList();

        // Leaderboard (28 days)
        List<LeaderboardEntryView> rawLeaderboard = circleIds.stream()
                .map(uid -> {
                    UserJpaEntity u = usersById.get(uid);
                    MemberStats st = statsByUser.getOrDefault(uid, MemberStats.empty());
                    return new LeaderboardEntryView(
                            0,
                            uid,
                            u != null ? u.getFullName() : "Atleta",
                            resolveAvatar(u),
                            uid.equals(meId),
                            st.volume28(),
                            st.completed28(),
                            st.sets28(),
                            st.streakDays(),
                            sharedStreakByFriendId.getOrDefault(uid, 0),
                            st.bestLoad28()
                    );
                })
                .sorted(Comparator.comparing(LeaderboardEntryView::totalVolumeKg).reversed()
                        .thenComparingInt(LeaderboardEntryView::completedWorkouts28d).reversed()
                        .thenComparingInt(LeaderboardEntryView::streakDays).reversed())
                .toList();

        List<LeaderboardEntryView> leaderboard = new ArrayList<>(rawLeaderboard.size());
        for (int i = 0; i < rawLeaderboard.size(); i++) {
            LeaderboardEntryView e = rawLeaderboard.get(i);
            leaderboard.add(new LeaderboardEntryView(
                    i + 1, e.userId(), e.fullName(), e.avatarUrl(), e.isMe(),
                    e.totalVolumeKg(), e.completedWorkouts28d(), e.completedSets28d(),
                    e.streakDays(), e.sharedStreakDays(), e.bestLoadKg()
            ));
        }

        // Exercise-by-exercise head-to-head duels (last 60 days)
        List<ExerciseDuelView> duels = buildExerciseDuels(meId, circleIds, usersById, setsByUser, logDateByUserAndLogId, since60);

        return new SocialOverviewView(
                myFriendCode,
                myStats.streakDays(),
                myStats.trainedToday(),
                friendViews,
                incomingViews,
                outgoingViews,
                inviteViews,
                stories,
                feedPosts,
                leaderboard,
                duels
        );
    }

    @Transactional(readOnly = true)
    public FriendProfileView getFriendProfile(UUID meId, UUID friendUserId) {
        if (friendUserId == null) {
            throw new BadRequestException("invalid-friend", "Amigo inválido.");
        }
        boolean isSelf = meId.equals(friendUserId);
        FriendshipJpaEntity friendship = null;
        if (!isSelf) {
            friendship = friendshipRepository.findBetween(meId, friendUserId)
                    .filter(f -> "ACCEPTED".equals(f.getStatus()))
                    .orElseThrow(() -> new ForbiddenOperationException("Você só pode ver o perfil de amigos confirmados."));
        }

        UserJpaEntity friend = userJpaRepository.findById(friendUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Perfil não encontrado."));

        LocalDate today = LocalDate.now();
        Instant now = Instant.now();
        LocalDate since28 = today.minusDays(27);

        List<TrainingLog> allLogs = trainingLogRepository.findByUserIdAndDateRange(friendUserId, today.minusYears(3), today);
        StreakResult streak = UserProgressService.calculateStreaks(allLogs, today);

        boolean trainedToday = false;
        LocalDate lastTrained = null;
        int totalCompleted = 0;
        int completed28 = 0;
        Map<UUID, LocalDate> logDates = new HashMap<>();

        for (TrainingLog log : allLogs) {
            logDates.put(log.getId(), log.getScheduledDate());
            if (log.getStatus() == TrainingLogStatus.COMPLETED) {
                totalCompleted++;
                if (log.getScheduledDate().equals(today)) {
                    trainedToday = true;
                }
                if (lastTrained == null || log.getScheduledDate().isAfter(lastTrained)) {
                    lastTrained = log.getScheduledDate();
                }
                if (!log.getScheduledDate().isBefore(since28)) {
                    completed28++;
                }
            }
        }

        List<WorkoutSetLog> allSets = workoutSetLogRepository.findAllByUserIdOrdered(friendUserId);
        BigDecimal volume28 = BigDecimal.ZERO;
        int sets28 = 0;
        Map<UUID, DuelPerformance> bestByExercise = new HashMap<>();

        for (WorkoutSetLog s : allSets) {
            LocalDate d = logDates.get(s.getTrainingLogId());
            if (d != null && !d.isBefore(since28)) {
                sets28++;
                if (s.getWeightUsed() != null && s.getRepsCompleted() != null && s.getRepsCompleted() > 0) {
                    volume28 = volume28.add(s.getWeightUsed().multiply(BigDecimal.valueOf(s.getRepsCompleted())));
                }
            }
            if (s.getWeightUsed() != null && s.getWeightUsed().compareTo(BigDecimal.ZERO) > 0
                    && s.getRepsCompleted() != null && s.getRepsCompleted() > 0) {
                BigDecimal e1rm = UserProgressService.calculateEstimated1Rm(s.getWeightUsed(), s.getRepsCompleted());
                if (e1rm == null) e1rm = s.getWeightUsed();
                DuelPerformance prev = bestByExercise.get(s.getExerciseId());
                if (prev == null || e1rm.compareTo(prev.estimated1Rm()) > 0) {
                    bestByExercise.put(
                            s.getExerciseId(),
                            new DuelPerformance(
                                    s.getWeightUsed().setScale(1, RoundingMode.HALF_UP),
                                    s.getRepsCompleted(),
                                    e1rm.setScale(1, RoundingMode.HALF_UP)
                            )
                    );
                }
            }
        }

        List<Map.Entry<UUID, DuelPerformance>> topEntries = bestByExercise.entrySet().stream()
                .sorted((a, b) -> b.getValue().estimated1Rm().compareTo(a.getValue().estimated1Rm()))
                .limit(5)
                .toList();
        Set<UUID> topExIds = topEntries.stream().map(Map.Entry::getKey).collect(Collectors.toSet());
        Map<UUID, Exercise> exMap = topExIds.isEmpty()
                ? Map.of()
                : exerciseRepository.findAllById(topExIds).stream()
                        .collect(Collectors.toMap(Exercise::getId, Function.identity()));

        List<FriendTopExerciseView> topExercises = new ArrayList<>();
        for (Map.Entry<UUID, DuelPerformance> entry : topEntries) {
            Exercise ex = exMap.get(entry.getKey());
            if (ex == null) continue;
            DuelPerformance p = entry.getValue();
            topExercises.add(new FriendTopExerciseView(
                    ex.getId(),
                    ex.getNamePt() != null && !ex.getNamePt().isBlank() ? ex.getNamePt() : ex.getNameEn(),
                    ex.getTargetMuscle(),
                    p.bestWeightKg(),
                    p.repsAtBest(),
                    p.estimated1Rm()
            ));
        }

        Optional<WorkoutSplit> activeSplitOpt = splitRepository.findActiveByUserId(friendUserId);
        String activeSplitName = activeSplitOpt.map(WorkoutSplit::getName).orElse(null);
        String activeSplitType = activeSplitOpt.map(s -> s.getSplitType() != null ? s.getSplitType().name() : null).orElse(null);
        Integer daysPerWeek = activeSplitOpt.map(WorkoutSplit::getDaysPerWeek).orElse(null);

        Instant storyCutoff = now.minus(STORY_TTL);
        Set<UUID> hiddenPostIds = new HashSet<>(moderationTicketRepository.findHiddenPostIdsForReporter(meId));
        List<WorkoutPostJpaEntity> friendPosts = new ArrayList<>();
        friendPosts.addAll(postRepository.findActiveStories(List.of(friendUserId), now, storyCutoff).stream()
                .filter(p -> !hiddenPostIds.contains(p.getId()))
                .toList());
        friendPosts.addAll(postRepository.findActiveFeedPosts(List.of(friendUserId), now).stream()
                .filter(p -> !hiddenPostIds.contains(p.getId()))
                .limit(12)
                .toList());
        List<UUID> postIds = friendPosts.stream().map(WorkoutPostJpaEntity::getId).toList();
        Map<UUID, List<WorkoutPostReactionJpaEntity>> reactionsByPost = postIds.isEmpty()
                ? Map.of()
                : reactionRepository.findByPostIdIn(postIds).stream()
                        .collect(Collectors.groupingBy(WorkoutPostReactionJpaEntity::getPostId));
        Map<UUID, Integer> commentCountsByPost = loadCommentCounts(postIds);

        List<WorkoutPostView> recentPosts = friendPosts.stream()
                .map(p -> toPostView(
                        p,
                        friend,
                        reactionsByPost.getOrDefault(p.getId(), List.of()),
                        commentCountsByPost.getOrDefault(p.getId(), 0),
                        meId
                ))
                .toList();

        return new FriendProfileView(
                friend.getId(),
                friend.getFullName(),
                ensureFriendCode(friend),
                resolveAvatar(friend),
                friend.getCreatedAt(),
                friend.getFitnessLevel() != null ? friend.getFitnessLevel().name() : null,
                friend.getPrimaryGoal() != null ? friend.getPrimaryGoal().name() : null,
                activeSplitName,
                activeSplitType,
                daysPerWeek,
                streak.currentStreakDays(),
                streak.longestStreakDays(),
                friendship != null ? friendship.getSharedStreakDays() : 0,
                trainedToday,
                lastTrained,
                totalCompleted,
                completed28,
                volume28.setScale(1, RoundingMode.HALF_UP),
                sets28,
                topExercises,
                recentPosts
        );
    }

    @Transactional(readOnly = true)
    public List<UserSearchResultView> searchUsers(UUID meId, String rawQuery) {
        String q = rawQuery == null ? "" : rawQuery.trim().replaceFirst("(?i)^FITRAA:", "").trim();
        // Strip SQL LIKE wildcard characters to block directory-scraping via "%%" or "__"
        String alnumOnly = q.replaceAll("[^\\p{L}\\p{N}]", "");
        if (q.length() < 2 || q.length() > 100 || alnumOnly.length() < 2) {
            return List.of();
        }
        String escapedLike = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        List<UserJpaEntity> found = userJpaRepository.searchDiscoverableUsers(meId, q, escapedLike, PageRequest.of(0, 12));
        if (found.isEmpty()) {
            return List.of();
        }

        Map<UUID, FriendshipJpaEntity> relByOther = new HashMap<>();
        for (FriendshipJpaEntity f : friendshipRepository.findAllInvolving(meId)) {
            relByOther.put(f.otherUserId(meId), f);
        }

        return found.stream().map(u -> {
            FriendshipJpaEntity f = relByOther.get(u.getId());
            String relStatus = "NONE";
            UUID friendshipId = null;
            if (f != null) {
                friendshipId = f.getId();
                if ("ACCEPTED".equals(f.getStatus())) {
                    relStatus = "FRIENDS";
                } else if (f.getRequesterId().equals(meId)) {
                    relStatus = "PENDING_SENT";
                } else {
                    relStatus = "PENDING_RECEIVED";
                }
            }
            return new UserSearchResultView(
                    u.getId(),
                    u.getFullName(),
                    ensureFriendCode(u),
                    resolveAvatar(u),
                    relStatus,
                    friendshipId
            );
        }).toList();
    }

    @Transactional
    public FriendRequestView sendFriendRequest(UUID meId, UUID targetUserId, String rawFriendCode) {
        UserJpaEntity target = null;
        if (targetUserId != null) {
            target = userJpaRepository.findById(targetUserId)
                    .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        } else if (rawFriendCode != null && !rawFriendCode.isBlank()) {
            String normalizedCode = normalizeFriendCode(rawFriendCode);
            target = userJpaRepository.findByFriendCodeIgnoreCase(normalizedCode)
                    .orElseThrow(() -> new ResourceNotFoundException("Nenhum atleta encontrado com o código " + normalizedCode + "."));
        } else {
            throw new BadRequestException("missing-friend-target", "Informe o nome na busca ou o código de amizade.");
        }

        if (target.getId().equals(meId)) {
            throw new BusinessRuleException("cannot-add-self", "Você não pode adicionar a si mesmo.");
        }

        Optional<FriendshipJpaEntity> existingOpt = friendshipRepository.findBetween(meId, target.getId());
        Instant now = Instant.now();
        if (existingOpt.isPresent()) {
            FriendshipJpaEntity existing = existingOpt.get();
            if ("ACCEPTED".equals(existing.getStatus())) {
                throw new ConflictException("Vocês já são amigos no FITRAA.");
            }
            // If the other person already sent us a request, accept it automatically!
            if (existing.getAddresseeId().equals(meId)) {
                existing.setStatus("ACCEPTED");
                existing.setUpdatedAt(now);
                FriendshipJpaEntity saved = friendshipRepository.save(existing);
                return toRequestView(saved, target.getId(), target, false);
            }
            throw new ConflictException("Convite de amizade já enviado para este usuário.");
        }

        FriendshipJpaEntity created = friendshipRepository.save(new FriendshipJpaEntity(
                UUID.randomUUID(),
                meId,
                target.getId(),
                "PENDING",
                0,
                null,
                now,
                now
        ));
        return toRequestView(created, target.getId(), target, false);
    }

    @Transactional
    public void respondFriendRequest(UUID meId, UUID friendshipId, boolean accept) {
        FriendshipJpaEntity f = friendshipRepository.findById(friendshipId)
                .orElseThrow(() -> new ResourceNotFoundException("Convite de amizade não encontrado."));
        if (!f.getAddresseeId().equals(meId)) {
            throw new ForbiddenOperationException("Apenas quem recebeu o convite pode responder.");
        }
        if (!"PENDING".equals(f.getStatus())) {
            throw new BusinessRuleException("request-already-handled", "Este convite já foi respondido.");
        }
        if (accept) {
            f.setStatus("ACCEPTED");
            f.setUpdatedAt(Instant.now());
            friendshipRepository.save(f);
        } else {
            friendshipRepository.delete(f);
        }
    }

    @Transactional
    public void removeFriendship(UUID meId, UUID friendshipId) {
        FriendshipJpaEntity f = friendshipRepository.findById(friendshipId)
                .orElseThrow(() -> new ResourceNotFoundException("Amizade não encontrada."));
        if (!f.getRequesterId().equals(meId) && !f.getAddresseeId().equals(meId)) {
            throw new ForbiddenOperationException("Você não tem permissão para remover esta amizade.");
        }
        friendshipRepository.delete(f);
    }

    @Transactional
    public JointInviteView inviteJointWorkout(UUID meId, UUID friendUserId, String rawMode, String rawNote) {
        if (friendUserId == null || friendUserId.equals(meId)) {
            throw new BadRequestException("invalid-friend", "Selecione um amigo válido.");
        }
        FriendshipJpaEntity friendship = friendshipRepository.findBetween(meId, friendUserId)
                .filter(f -> "ACCEPTED".equals(f.getStatus()))
                .orElseThrow(() -> new ForbiddenOperationException("Adicione este usuário como amigo antes de convidar para treinar juntos."));

        String mode = (rawMode == null || rawMode.isBlank()) ? "SENDER_WORKOUT" : rawMode.trim().toUpperCase();
        if (!VALID_JOINT_MODES.contains(mode)) {
            throw new BadRequestException("invalid-joint-mode", "Modo inválido. Escolha Meu treino, Treino do amigo ou Misto.");
        }

        LocalDate today = LocalDate.now();
        boolean alreadyPendingToday = jointInviteRepository.findRecentInvolving(meId, today).stream()
                .anyMatch(inv -> "PENDING".equals(inv.getStatus())
                        && today.equals(inv.getScheduledDate())
                        && ((inv.getSenderId().equals(meId) && inv.getReceiverId().equals(friendUserId))
                        || (inv.getSenderId().equals(friendUserId) && inv.getReceiverId().equals(meId))));
        if (alreadyPendingToday) {
            throw new ConflictException("Já existe um convite de treino pendente entre vocês para hoje.");
        }
        String note = rawNote == null ? null : rawNote.trim();
        if (note != null && note.length() > 400) {
            note = note.substring(0, 400);
        }
        ContentModerationEngine.assertTextAllowed(note);

        UserJpaEntity sender = userJpaRepository.findById(meId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        UserJpaEntity receiver = userJpaRepository.findById(friendUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Amigo não encontrado."));

        String title = resolveJointTitle(meId, friendUserId, mode, today, sender.getFullName(), receiver.getFullName());

        JointWorkoutInviteJpaEntity saved = jointInviteRepository.save(new JointWorkoutInviteJpaEntity(
                UUID.randomUUID(),
                meId,
                friendUserId,
                today,
                mode,
                "PENDING",
                title,
                note,
                Instant.now(),
                null
        ));

        return new JointInviteView(
                saved.getId(),
                meId,
                sender.getFullName(),
                resolveAvatar(sender),
                friendUserId,
                receiver.getFullName(),
                resolveAvatar(receiver),
                saved.getScheduledDate(),
                saved.getMode(),
                saved.getStatus(),
                saved.getWorkoutTitle(),
                saved.getNote(),
                false,
                saved.getCreatedAt()
        );
    }

    @Transactional
    public JointInviteView respondJointWorkout(UUID meId, UUID inviteId, boolean accept) {
        JointWorkoutInviteJpaEntity invite = jointInviteRepository.findById(inviteId)
                .orElseThrow(() -> new ResourceNotFoundException("Convite de treino não encontrado."));
        if (!invite.getReceiverId().equals(meId)) {
            throw new ForbiddenOperationException("Apenas o amigo convidado pode confirmar este treino.");
        }
        if (!"PENDING".equals(invite.getStatus())) {
            throw new BusinessRuleException("invite-already-handled", "Este convite de treino já foi respondido.");
        }

        UserJpaEntity sender = userJpaRepository.findById(invite.getSenderId()).orElse(null);
        UserJpaEntity receiver = userJpaRepository.findById(invite.getReceiverId()).orElse(null);
        Instant now = Instant.now();

        if (!accept) {
            invite.setStatus("DECLINED");
            invite.setRespondedAt(now);
            jointInviteRepository.save(invite);
            return toInviteView(invite, sender, receiver, true);
        }

        // Re-verify active ACCEPTED friendship and non-past scheduled date (prevents post-unfriend cross-user IDOR mutation)
        Optional<FriendshipJpaEntity> activeFriendship = friendshipRepository.findBetween(invite.getSenderId(), meId);
        if (activeFriendship.isEmpty() || !"ACCEPTED".equals(activeFriendship.get().getStatus())) {
            invite.setStatus("DECLINED");
            invite.setRespondedAt(now);
            jointInviteRepository.save(invite);
            throw new ForbiddenOperationException("Você precisa ser amigo deste usuário para confirmar o treino em dupla.");
        }
        LocalDate date = invite.getScheduledDate();
        if (date != null && date.isBefore(LocalDate.now().minusDays(1))) {
            invite.setStatus("DECLINED");
            invite.setRespondedAt(now);
            jointInviteRepository.save(invite);
            throw new BusinessRuleException("invite-expired", "Este convite de treino expirou.");
        }
        List<CustomWorkoutItemSpec> senderItems = resolveTodayWorkoutSpecs(invite.getSenderId(), date);
        List<CustomWorkoutItemSpec> receiverItems = resolveTodayWorkoutSpecs(invite.getReceiverId(), date);

        List<CustomWorkoutItemSpec> chosenItems;
        if ("SENDER_WORKOUT".equals(invite.getMode())) {
            chosenItems = !senderItems.isEmpty() ? senderItems : receiverItems;
        } else if ("RECEIVER_WORKOUT".equals(invite.getMode())) {
            chosenItems = !receiverItems.isEmpty() ? receiverItems : senderItems;
        } else {
            chosenItems = blendHybridSpecs(senderItems, receiverItems);
        }

        if (chosenItems.isEmpty()) {
            throw new BusinessRuleException(
                    "no-workout-items-to-share",
                    "Nenhum dos dois possui exercícios planejados para hoje. Crie ou ative uma rotina antes de confirmar."
            );
        }

        String partnerLabelSender = receiver != null ? firstName(receiver.getFullName()) : "amigo";
        String partnerLabelReceiver = sender != null ? firstName(sender.getFullName()) : "amigo";
        String finalTitle = invite.getWorkoutTitle() != null && !invite.getWorkoutTitle().isBlank()
                ? invite.getWorkoutTitle()
                : "Treino em Dupla";

        // Apply to receiver (who just confirmed) and, for RECEIVER_WORKOUT or HYBRID, also update sender if they haven't logged sets yet
        if ("SENDER_WORKOUT".equals(invite.getMode())) {
            applyJointSpecsToUserDate(invite.getReceiverId(), date, finalTitle,
                    "Treino em dupla com " + partnerLabelReceiver + ".", chosenItems, true);
        } else if ("RECEIVER_WORKOUT".equals(invite.getMode())) {
            applyJointSpecsToUserDate(invite.getSenderId(), date, finalTitle,
                    "Treino em dupla com " + partnerLabelSender + ".", chosenItems, false);
        } else {
            applyJointSpecsToUserDate(invite.getReceiverId(), date, finalTitle,
                    "Treino misto em dupla com " + partnerLabelReceiver + ".", chosenItems, true);
            applyJointSpecsToUserDate(invite.getSenderId(), date, finalTitle,
                    "Treino misto em dupla com " + partnerLabelSender + ".", chosenItems, false);
        }

        invite.setStatus("ACCEPTED");
        invite.setRespondedAt(now);
        jointInviteRepository.save(invite);

        return toInviteView(invite, sender, receiver, true);
    }

    @Transactional
    public WorkoutPostView createWorkoutPost(
            UUID meId,
            MultipartFile file,
            String rawPostType,
            String rawCaption
    ) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("missing-photo", "Selecione uma foto do seu treino para postar.");
        }
        if (file.getSize() > UserAvatarService.MAX_AVATAR_BYTES) {
            throw new BadRequestException("photo-too-large", "A foto deve ter no máximo 5 MB.");
        }
        String postType = (rawPostType == null || rawPostType.isBlank()) ? "STORY" : rawPostType.trim().toUpperCase();
        if (!VALID_POST_TYPES.contains(postType)) {
            throw new BadRequestException("invalid-post-type", "Tipo inválido. Escolha STORY ou FEED.");
        }
        String caption = rawCaption == null ? null : rawCaption.trim();
        if (caption != null && caption.length() > 280) {
            caption = caption.substring(0, 280);
        }
        ContentModerationEngine.assertTextAllowed(caption);

        byte[] rawBytes;
        try {
            rawBytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("invalid-photo", "Não foi possível ler a imagem enviada.");
        }
        UserAvatarService.DetectedImageFormat sanitized = UserAvatarService.detectAndSanitize(rawBytes);
        ContentModerationEngine.assertImageAllowed(sanitized.sanitizedBytes(), file.getOriginalFilename());

        UserJpaEntity author = userJpaRepository.findById(meId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        LocalDate today = LocalDate.now();
        Optional<TrainingLog> todayLogOpt = trainingLogRepository.findByUserIdAndScheduledDate(meId, today);
        UUID logId = todayLogOpt.map(TrainingLog::getId).orElse(null);
        String workoutTitle = resolveDayTitle(meId, today, todayLogOpt.orElse(null));

        List<TrainingLog> recentLogs = trainingLogRepository.findByUserIdAndDateRange(meId, today.minusDays(120), today);
        int streakDays = UserProgressService.calculateStreaks(recentLogs, today).currentStreakDays();

        UUID postId = UUID.randomUUID();
        String objectKey = "social/" + meId + "/" + postId + "." + sanitized.extension();
        mediaStoragePort.upload(objectKey, sanitized.sanitizedBytes(), sanitized.contentType());

        Instant now = Instant.now();
        Instant expiresAt = "STORY".equals(postType) ? now.plus(STORY_TTL) : now.plus(FEED_TTL);

        WorkoutPostJpaEntity saved = postRepository.save(new WorkoutPostJpaEntity(
                postId,
                meId,
                logId,
                postType,
                objectKey,
                caption,
                workoutTitle,
                streakDays,
                expiresAt,
                now
        ));

        return toPostView(saved, author, List.of(), 0, meId);
    }

    @Transactional
    public WorkoutPostView toggleReaction(UUID meId, UUID postId, String rawEmoji) {
        String emoji = rawEmoji == null ? "" : rawEmoji.trim().toUpperCase();
        if (!VALID_EMOJIS.contains(emoji)) {
            throw new BadRequestException("invalid-emoji", "Reação inválida.");
        }
        WorkoutPostJpaEntity post = assertCanAccessPost(meId, postId);

        Optional<WorkoutPostReactionJpaEntity> existing = reactionRepository.findByPostIdAndUserId(postId, meId);
        if (existing.isPresent()) {
            WorkoutPostReactionJpaEntity cur = existing.get();
            if (cur.getEmoji().equals(emoji)) {
                reactionRepository.delete(cur);
            } else {
                cur.setEmoji(emoji);
                reactionRepository.save(cur);
            }
        } else {
            reactionRepository.save(new WorkoutPostReactionJpaEntity(
                    UUID.randomUUID(), postId, meId, emoji, Instant.now()
            ));
        }

        UserJpaEntity author = userJpaRepository.findById(post.getUserId()).orElse(null);
        List<WorkoutPostReactionJpaEntity> reactions = reactionRepository.findByPostIdIn(List.of(postId));
        int commentCount = loadCommentCounts(List.of(postId)).getOrDefault(postId, 0);
        return toPostView(post, author, reactions, commentCount, meId);
    }

    @Transactional(readOnly = true)
    public List<PostCommentView> listComments(UUID meId, UUID postId) {
        assertCanAccessPost(meId, postId);
        List<WorkoutPostCommentJpaEntity> allEntities = commentRepository.findByPostIdOrderByCreatedAtAsc(postId);
        List<WorkoutPostCommentJpaEntity> entities = allEntities.size() > 100
                ? allEntities.subList(allEntities.size() - 100, allEntities.size())
                : allEntities;
        if (entities.isEmpty()) {
            return List.of();
        }
        Set<UUID> authorIds = entities.stream().map(WorkoutPostCommentJpaEntity::getUserId).collect(Collectors.toSet());
        Map<UUID, UserJpaEntity> authors = userJpaRepository.findAllById(authorIds).stream()
                .collect(Collectors.toMap(UserJpaEntity::getId, Function.identity()));
        return entities.stream().map(c -> {
            UserJpaEntity u = authors.get(c.getUserId());
            return new PostCommentView(
                    c.getId(),
                    c.getPostId(),
                    c.getUserId(),
                    u != null ? u.getFullName() : "Atleta",
                    resolveAvatar(u),
                    c.getContent(),
                    c.getUserId().equals(meId),
                    c.getCreatedAt()
            );
        }).toList();
    }

    @Transactional
    public PostCommentView addComment(UUID meId, UUID postId, String rawContent) {
        assertCanAccessPost(meId, postId);
        String content = rawContent == null ? "" : rawContent.trim();
        if (content.isEmpty() || content.length() > 320) {
            throw new BadRequestException("invalid-comment", "Escreva um comentário entre 1 e 320 caracteres.");
        }
        ContentModerationEngine.assertTextAllowed(content);

        UserJpaEntity author = userJpaRepository.findById(meId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        WorkoutPostCommentJpaEntity saved = commentRepository.save(new WorkoutPostCommentJpaEntity(
                UUID.randomUUID(),
                postId,
                meId,
                content,
                Instant.now()
        ));

        return new PostCommentView(
                saved.getId(),
                saved.getPostId(),
                saved.getUserId(),
                author.getFullName(),
                resolveAvatar(author),
                saved.getContent(),
                true,
                saved.getCreatedAt()
        );
    }

    @Transactional
    public void deleteComment(UUID meId, UUID postId, UUID commentId) {
        WorkoutPostJpaEntity post = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Publicação não encontrada."));
        WorkoutPostCommentJpaEntity comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comentário não encontrado."));
        if (!comment.getPostId().equals(postId)) {
            throw new ResourceNotFoundException("Comentário não pertence a esta publicação.");
        }
        if (!comment.getUserId().equals(meId) && !post.getUserId().equals(meId)) {
            throw new ForbiddenOperationException("Você só pode excluir seus próprios comentários ou comentários em sua publicação.");
        }
        commentRepository.delete(comment);
    }

    @Transactional
    public ModerationTicketView reportPost(
            UUID meId,
            UUID postId,
            String rawReasonCategory,
            String rawTicketContent,
            Boolean hideForReporter
    ) {
        WorkoutPostJpaEntity post = assertCanAccessPost(meId, postId);
        if (post.getUserId().equals(meId)) {
            throw new BusinessRuleException("cannot-report-own-post", "Você pode excluir sua própria publicação diretamente.");
        }
        if (moderationTicketRepository.existsByReporterUserIdAndPostId(meId, postId)) {
            throw new ConflictException("Você já enviou uma denúncia para esta publicação. Nossa equipe está analisando.");
        }

        String category = (rawReasonCategory == null || rawReasonCategory.isBlank())
                ? "OTHER"
                : rawReasonCategory.trim().toUpperCase();
        if (!VALID_REPORT_REASONS.contains(category)) {
            category = "OTHER";
        }
        String ticketText = rawTicketContent == null ? "" : rawTicketContent.trim();
        if (ticketText.length() < 8 || ticketText.length() > 1000) {
            throw new BadRequestException("invalid-report-text", "Descreva o motivo da denúncia (mínimo 8 caracteres).");
        }

        UserJpaEntity reporter = userJpaRepository.findById(meId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        UserJpaEntity reported = userJpaRepository.findById(post.getUserId()).orElse(null);

        UUID ticketId = UUID.randomUUID();
        String evidenceKey = post.getMediaObjectKey();
        byte[] evidenceBytes = null;
        String evidenceContentType = "image/jpeg";
        String evidenceExt = "jpg";

        // Snapshot & preserve the reported image separately so deleting the post never destroys evidence
        Optional<MediaStoragePort.StoredMedia> storedOpt = mediaStoragePort.download(post.getMediaObjectKey());
        if (storedOpt.isPresent()) {
            MediaStoragePort.StoredMedia stored = storedOpt.get();
            evidenceBytes = stored.content();
            if (stored.contentType() != null && !stored.contentType().isBlank()) {
                evidenceContentType = stored.contentType();
                if (evidenceContentType.contains("png")) evidenceExt = "png";
                else if (evidenceContentType.contains("webp")) evidenceExt = "webp";
            }
            String preservedKey = "moderation/" + ticketId + "." + evidenceExt;
            mediaStoragePort.upload(preservedKey, evidenceBytes, evidenceContentType);
            evidenceKey = preservedKey;
        }

        boolean hide = hideForReporter == null || hideForReporter;
        Instant now = Instant.now();
        SocialModerationTicketJpaEntity saved = moderationTicketRepository.save(
                new SocialModerationTicketJpaEntity(
                        ticketId,
                        meId,
                        post.getUserId(),
                        post.getId(),
                        post.getPostType(),
                        category,
                        ticketText,
                        post.getCaption(),
                        evidenceKey,
                        hide,
                        "OPEN",
                        now
                )
        );

        String protocol = ticketId.toString().substring(0, 8).toUpperCase();
        emailSenderPort.sendModerationReportEmail(
                ticketId,
                reporter.getFullName(),
                reporter.getEmail(),
                post.getUserId(),
                reported != null ? reported.getFullName() : "Atleta",
                post.getId(),
                post.getPostType(),
                category,
                ticketText,
                post.getCaption(),
                mediaStoragePort.resolveUrl(post.getMediaObjectKey()),
                evidenceBytes,
                evidenceContentType,
                "denuncia-" + protocol + "." + evidenceExt
        );

        return new ModerationTicketView(
                saved.getId(),
                protocol,
                saved.getReasonCategory(),
                saved.getStatus(),
                saved.isHideForReporter(),
                saved.getCreatedAt()
        );
    }

    private WorkoutPostJpaEntity assertCanAccessPost(UUID meId, UUID postId) {
        WorkoutPostJpaEntity post = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Publicação não encontrada."));
        Instant now = Instant.now();
        boolean storyExpiredByCreation = "STORY".equals(post.getPostType())
                && post.getCreatedAt() != null
                && !post.getCreatedAt().isAfter(now.minus(STORY_TTL));
        if (storyExpiredByCreation || (post.getExpiresAt() != null && !post.getExpiresAt().isAfter(now))) {
            throw new ResourceNotFoundException("Esta publicação já expirou.");
        }
        if (!post.getUserId().equals(meId)) {
            boolean isFriend = friendshipRepository.findBetween(meId, post.getUserId())
                    .map(f -> "ACCEPTED".equals(f.getStatus()))
                    .orElse(false);
            if (!isFriend) {
                throw new ForbiddenOperationException("Apenas amigos podem interagir com esta publicação.");
            }
        }
        return post;
    }

    private Map<UUID, Integer> loadCommentCounts(Collection<UUID> postIds) {
        if (postIds == null || postIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Integer> counts = new HashMap<>();
        for (Object[] row : commentRepository.countByPostIdIn(postIds)) {
            if (row != null && row.length >= 2 && row[0] instanceof UUID pid && row[1] instanceof Number cnt) {
                counts.put(pid, cnt.intValue());
            }
        }
        return counts;
    }

    @Transactional
    public void deletePost(UUID meId, UUID postId) {
        WorkoutPostJpaEntity post = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Publicação não encontrada."));
        if (!post.getUserId().equals(meId)) {
            throw new ForbiddenOperationException("Você só pode excluir suas próprias publicações.");
        }
        String key = post.getMediaObjectKey();
        postRepository.delete(post);
        if (key != null && !key.isBlank()) {
            mediaStoragePort.delete(key);
        }
    }

    /**
     * Called whenever a user completes a workout on {@code completedDate}.
     * Updates shared duo streaks for every accepted friend who ALSO completed a workout on {@code completedDate},
     * and marks any ACCEPTED joint workout invites for that date as COMPLETED once both finish.
     */
    @Transactional
    public void onWorkoutCompleted(UUID userId, LocalDate completedDate) {
        if (userId == null || completedDate == null) {
            return;
        }
        Instant now = Instant.now();
        List<FriendshipJpaEntity> accepted = friendshipRepository.findAcceptedInvolving(userId);
        for (FriendshipJpaEntity f : accepted) {
            UUID friendId = f.otherUserId(userId);
            boolean friendCompletedSameDay = trainingLogRepository.findByUserIdAndScheduledDate(friendId, completedDate)
                    .map(l -> l.getStatus() == TrainingLogStatus.COMPLETED)
                    .orElse(false);
            if (!friendCompletedSameDay) {
                continue;
            }
            LocalDate lastShared = f.getLastSharedStreakDate();
            if (lastShared != null && !lastShared.isBefore(completedDate)) {
                continue; // Already counted today
            }
            if (lastShared != null && !lastShared.isBefore(completedDate.minusDays(2))) {
                f.setSharedStreakDays(f.getSharedStreakDays() + 1);
            } else {
                f.setSharedStreakDays(1);
            }
            f.setLastSharedStreakDate(completedDate);
            f.setUpdatedAt(now);
            friendshipRepository.save(f);
        }

        List<JointWorkoutInviteJpaEntity> activeJoint = jointInviteRepository.findAcceptedForUserOnDate(userId, completedDate);
        for (JointWorkoutInviteJpaEntity inv : activeJoint) {
            UUID partnerId = inv.getSenderId().equals(userId) ? inv.getReceiverId() : inv.getSenderId();
            boolean partnerCompleted = trainingLogRepository.findByUserIdAndScheduledDate(partnerId, completedDate)
                    .map(l -> l.getStatus() == TrainingLogStatus.COMPLETED)
                    .orElse(false);
            if (partnerCompleted) {
                inv.setStatus("COMPLETED");
                jointInviteRepository.save(inv);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private List<ExerciseDuelView> buildExerciseDuels(
            UUID meId,
            Set<UUID> circleIds,
            Map<UUID, UserJpaEntity> usersById,
            Map<UUID, List<WorkoutSetLog>> setsByUser,
            Map<UUID, Map<UUID, LocalDate>> logDateByUserAndLogId,
            LocalDate since60
    ) {
        // exerciseId -> (userId -> best performance)
        Map<UUID, Map<UUID, DuelPerformance>> perfByExercise = new HashMap<>();

        for (UUID uid : circleIds) {
            Map<UUID, LocalDate> logDates = logDateByUserAndLogId.getOrDefault(uid, Map.of());
            for (WorkoutSetLog s : setsByUser.getOrDefault(uid, List.of())) {
                LocalDate d = logDates.get(s.getTrainingLogId());
                if (d == null || d.isBefore(since60)) {
                    continue;
                }
                if (s.getWeightUsed() == null || s.getWeightUsed().compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                int reps = s.getRepsCompleted() != null ? s.getRepsCompleted() : 0;
                if (reps <= 0) {
                    continue;
                }
                BigDecimal e1rm = UserProgressService.calculateEstimated1Rm(s.getWeightUsed(), reps);
                if (e1rm == null) {
                    e1rm = s.getWeightUsed();
                }
                Map<UUID, DuelPerformance> byUser = perfByExercise.computeIfAbsent(s.getExerciseId(), k -> new HashMap<>());
                DuelPerformance prev = byUser.get(uid);
                if (prev == null || e1rm.compareTo(prev.estimated1Rm()) > 0
                        || (e1rm.compareTo(prev.estimated1Rm()) == 0 && s.getWeightUsed().compareTo(prev.bestWeightKg()) > 0)) {
                    byUser.put(uid, new DuelPerformance(s.getWeightUsed().setScale(1, RoundingMode.HALF_UP), reps, e1rm.setScale(1, RoundingMode.HALF_UP)));
                }
            }
        }

        // Keep exercises with >= 2 participants (or if solo, top 4 of user's own PRs so UI stays inspiring)
        List<Map.Entry<UUID, Map<UUID, DuelPerformance>>> shared = perfByExercise.entrySet().stream()
                .filter(e -> e.getValue().size() >= 2)
                .sorted((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()))
                .limit(8)
                .toList();

        if (shared.isEmpty()) {
            shared = perfByExercise.entrySet().stream()
                    .filter(e -> e.getValue().containsKey(meId))
                    .limit(4)
                    .toList();
        }

        if (shared.isEmpty()) {
            return List.of();
        }

        Set<UUID> exIds = shared.stream().map(Map.Entry::getKey).collect(Collectors.toSet());
        Map<UUID, Exercise> exercisesById = exerciseRepository.findAllById(exIds).stream()
                .collect(Collectors.toMap(Exercise::getId, Function.identity()));

        List<ExerciseDuelView> result = new ArrayList<>();
        for (Map.Entry<UUID, Map<UUID, DuelPerformance>> entry : shared) {
            Exercise ex = exercisesById.get(entry.getKey());
            if (ex == null) continue;
            List<ExerciseDuelParticipantView> participants = entry.getValue().entrySet().stream()
                    .map(pe -> {
                        UserJpaEntity u = usersById.get(pe.getKey());
                        DuelPerformance perf = pe.getValue();
                        return new ExerciseDuelParticipantView(
                                pe.getKey(),
                                u != null ? u.getFullName() : "Atleta",
                                resolveAvatar(u),
                                pe.getKey().equals(meId),
                                perf.bestWeightKg(),
                                perf.repsAtBest(),
                                perf.estimated1Rm()
                        );
                    })
                    .sorted(Comparator.comparing(ExerciseDuelParticipantView::estimated1RmKg).reversed())
                    .toList();

            result.add(new ExerciseDuelView(
                    ex.getId(),
                    ex.getNamePt() != null && !ex.getNamePt().isBlank() ? ex.getNamePt() : ex.getNameEn(),
                    ex.getTargetMuscle(),
                    participants
            ));
        }
        return result;
    }

    private List<CustomWorkoutItemSpec> resolveTodayWorkoutSpecs(UUID userId, LocalDate date) {
        Optional<TrainingLog> logOpt = trainingLogRepository.findByUserIdAndScheduledDate(userId, date);
        if (logOpt.isPresent()) {
            TrainingLog log = logOpt.get();
            if (log.getSessionMode() != TrainingSessionMode.STANDARD
                    && log.getCustomItems() != null
                    && !log.getCustomItems().isEmpty()) {
                return cloneSpecs(log.getCustomItems());
            }
            if (log.getSplitDayId() != null) {
                List<WorkoutItem> items = workoutItemRepository.findBySplitDayIdOrderByOrderIndexAsc(log.getSplitDayId());
                if (!items.isEmpty()) {
                    return toSpecs(items);
                }
            }
        }

        Optional<WorkoutSplit> activeSplitOpt = splitRepository.findActiveByUserId(userId);
        if (activeSplitOpt.isEmpty()) {
            return List.of();
        }
        WorkoutSplit split = activeSplitOpt.get();
        List<SplitDay> days = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(split.getId());
        ScheduledDayAssignment assignment = AnnualCalendarService.resolveDateWithHolidayAdaptation(date, split.getSplitType(), days);
        SplitDay targetDay = (assignment != null && assignment.splitDay() != null && !assignment.splitDay().isRestDay())
                ? assignment.splitDay()
                : days.stream().filter(d -> !d.isRestDay()).findFirst().orElse(null);

        if (targetDay == null) {
            return List.of();
        }
        return toSpecs(workoutItemRepository.findBySplitDayIdOrderByOrderIndexAsc(targetDay.getId()));
    }

    private List<CustomWorkoutItemSpec> blendHybridSpecs(
            List<CustomWorkoutItemSpec> a,
            List<CustomWorkoutItemSpec> b
    ) {
        List<CustomWorkoutItemSpec> blended = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        int maxLen = Math.max(a.size(), b.size());
        int idx = 0;
        for (int i = 0; i < maxLen && blended.size() < 7; i++) {
            if (i < a.size()) {
                CustomWorkoutItemSpec spec = a.get(i);
                if (seen.add(spec.exerciseId())) {
                    blended.add(reindexed(spec, idx++));
                }
            }
            if (blended.size() >= 7) break;
            if (i < b.size()) {
                CustomWorkoutItemSpec spec = b.get(i);
                if (seen.add(spec.exerciseId())) {
                    blended.add(reindexed(spec, idx++));
                }
            }
        }
        return blended;
    }

    private void applyJointSpecsToUserDate(
            UUID userId,
            LocalDate date,
            String title,
            String note,
            List<CustomWorkoutItemSpec> specs,
            boolean strictIfSetsLogged
    ) {
        TrainingLog log = trainingLogRepository.findByUserIdAndScheduledDate(userId, date).orElse(null);
        if (log == null) {
            Optional<WorkoutSplit> activeSplitOpt = splitRepository.findActiveByUserId(userId);
            Optional<BrazilianHoliday> holidayOpt = BrazilianHolidayCalendar.findHoliday(date);
            TrainingLog candidate = TrainingLog.createScheduled(
                    userId,
                    activeSplitOpt.map(WorkoutSplit::getId).orElse(null),
                    null,
                    date,
                    TrainingLogStatus.PLANNED,
                    holidayOpt.map(BrazilianHoliday::namePt).orElse(null),
                    null,
                    Instant.now()
            );
            trainingLogRepository.insertIfAbsent(candidate);
            log = trainingLogRepository.findByUserIdAndScheduledDate(userId, date)
                    .orElseThrow(() -> new ResourceNotFoundException("Registro de treino não encontrado."));
        }

        List<WorkoutSetLog> existingSets = workoutSetLogRepository.findByTrainingLogIdOrderByCompletedAtAsc(log.getId());
        if (!existingSets.isEmpty() || log.getStatus() == TrainingLogStatus.COMPLETED) {
            if (strictIfSetsLogged) {
                throw new BusinessRuleException(
                        "already-started-today",
                        "Você já iniciou ou concluiu o treino de hoje. Remova as séries registradas para aplicar o treino em dupla."
                );
            }
            return;
        }

        log.activateCustomAiDay(title, cloneSpecs(specs), note, Instant.now());
        trainingLogRepository.save(log);
    }

    private String resolveJointTitle(
            UUID senderId,
            UUID receiverId,
            String mode,
            LocalDate date,
            String senderName,
            String receiverName
    ) {
        if ("SENDER_WORKOUT".equals(mode)) {
            String base = resolveDayTitle(senderId, date, trainingLogRepository.findByUserIdAndScheduledDate(senderId, date).orElse(null));
            return base + " (com " + firstName(senderName) + ")";
        }
        if ("RECEIVER_WORKOUT".equals(mode)) {
            String base = resolveDayTitle(receiverId, date, trainingLogRepository.findByUserIdAndScheduledDate(receiverId, date).orElse(null));
            return base + " (com " + firstName(receiverName) + ")";
        }
        return "Treino Misto · " + firstName(senderName) + " & " + firstName(receiverName);
    }

    private String resolveDayTitle(UUID userId, LocalDate date, TrainingLog log) {
        if (log != null && log.getCustomTitle() != null && !log.getCustomTitle().isBlank()) {
            return log.getCustomTitle();
        }
        if (log != null && log.getSplitDayId() != null) {
            SplitDay sd = splitDayRepository.findById(log.getSplitDayId()).orElse(null);
            if (sd != null && sd.getName() != null && !sd.getName().isBlank()) {
                return sd.getName();
            }
        }
        Optional<WorkoutSplit> activeSplitOpt = splitRepository.findActiveByUserId(userId);
        if (activeSplitOpt.isPresent()) {
            List<SplitDay> days = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(activeSplitOpt.get().getId());
            ScheduledDayAssignment assignment = AnnualCalendarService.resolveDateWithHolidayAdaptation(date, activeSplitOpt.get().getSplitType(), days);
            if (assignment != null && assignment.splitDay() != null && !assignment.splitDay().isRestDay()) {
                return assignment.splitDay().getName();
            }
        }
        return "Treino do Dia";
    }

    private static List<CustomWorkoutItemSpec> toSpecs(List<WorkoutItem> items) {
        List<CustomWorkoutItemSpec> out = new ArrayList<>(items.size());
        int idx = 0;
        for (WorkoutItem item : items) {
            out.add(new CustomWorkoutItemSpec(
                    UUID.randomUUID(),
                    item.getExerciseId(),
                    idx++,
                    item.getSetMode() != null ? item.getSetMode() : SetMode.STANDARD,
                    item.getTrainingTechnique() != null ? item.getTrainingTechnique() : TrainingTechnique.STRAIGHT_SETS,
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
                    null
            ));
        }
        return out;
    }

    private static List<CustomWorkoutItemSpec> cloneSpecs(List<CustomWorkoutItemSpec> specs) {
        List<CustomWorkoutItemSpec> out = new ArrayList<>(specs.size());
        int idx = 0;
        for (CustomWorkoutItemSpec s : specs) {
            out.add(reindexed(s, idx++));
        }
        return out;
    }

    private static CustomWorkoutItemSpec reindexed(CustomWorkoutItemSpec s, int idx) {
        return new CustomWorkoutItemSpec(
                UUID.randomUUID(),
                s.exerciseId(),
                idx,
                s.setMode() != null ? s.setMode() : SetMode.STANDARD,
                s.trainingTechnique() != null ? s.trainingTechnique() : TrainingTechnique.STRAIGHT_SETS,
                s.cadence(),
                s.supersetGroup(),
                s.setsCount(),
                s.repsTarget(),
                s.workSeconds(),
                s.restSeconds(),
                s.intraRestSeconds(),
                s.clustersPerSet(),
                s.targetWeight(),
                s.notes(),
                s.originalExerciseName()
        );
    }

    private FriendRequestView toRequestView(FriendshipJpaEntity f, UUID userId, UserJpaEntity u, boolean incoming) {
        return new FriendRequestView(
                f.getId(),
                userId,
                u != null ? u.getFullName() : "Atleta",
                resolveAvatar(u),
                incoming,
                f.getCreatedAt()
        );
    }

    private JointInviteView toInviteView(JointWorkoutInviteJpaEntity inv, UserJpaEntity s, UserJpaEntity r, boolean incoming) {
        return new JointInviteView(
                inv.getId(),
                inv.getSenderId(),
                s != null ? s.getFullName() : "Atleta",
                resolveAvatar(s),
                inv.getReceiverId(),
                r != null ? r.getFullName() : "Atleta",
                resolveAvatar(r),
                inv.getScheduledDate(),
                inv.getMode(),
                inv.getStatus(),
                inv.getWorkoutTitle(),
                inv.getNote(),
                incoming,
                inv.getCreatedAt()
        );
    }

    private WorkoutPostView toPostView(
            WorkoutPostJpaEntity p,
            UserJpaEntity author,
            List<WorkoutPostReactionJpaEntity> reactions,
            int commentCount,
            UUID meId
    ) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("FIRE", 0);
        counts.put("MUSCLE", 0);
        counts.put("CLAP", 0);
        counts.put("HEART", 0);
        counts.put("TROPHY", 0);
        counts.put("SHOCK", 0);
        String myReaction = null;
        for (WorkoutPostReactionJpaEntity r : reactions) {
            counts.merge(r.getEmoji(), 1, Integer::sum);
            if (r.getUserId().equals(meId)) {
                myReaction = r.getEmoji();
            }
        }
        Instant signedExpiry = Instant.now().plus(Duration.ofMinutes(60));
        if (p.getExpiresAt() != null && p.getExpiresAt().isBefore(signedExpiry)) {
            signedExpiry = p.getExpiresAt();
        }
        String resolvedSocialMediaUrl = (p.getMediaObjectKey() != null && !p.getMediaObjectKey().isBlank())
                ? signedMediaUrlService.signObjectPath(p.getMediaObjectKey(), signedExpiry)
                : null;
        return new WorkoutPostView(
                p.getId(),
                p.getUserId(),
                author != null ? author.getFullName() : "Atleta",
                resolveAvatar(author),
                p.getPostType(),
                resolvedSocialMediaUrl,
                p.getCaption(),
                p.getWorkoutTitle(),
                p.getStreakDays(),
                p.getUserId().equals(meId),
                myReaction,
                counts,
                commentCount,
                p.getExpiresAt(),
                p.getCreatedAt()
        );
    }

    private String resolveAvatar(UserJpaEntity u) {
        if (u == null || u.getAvatarObjectKey() == null || u.getAvatarObjectKey().isBlank()) {
            return null;
        }
        return mediaStoragePort.resolveUrl(u.getAvatarObjectKey());
    }

    private static String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) return "Atleta";
        return fullName.trim().split("\\s+")[0];
    }

    private static String ensureFriendCode(UserJpaEntity u) {
        if (u == null) return "FIT-000000";
        if (u.getFriendCode() != null && !u.getFriendCode().isBlank()) {
            return u.getFriendCode().trim().toUpperCase();
        }
        return "FIT-" + u.getId().toString().replace("-", "").substring(0, 6).toUpperCase();
    }

    private static String normalizeFriendCode(String raw) {
        String cleaned = raw.trim().toUpperCase().replaceAll("[^A-Z0-9-]", "");
        if (cleaned.startsWith("FIT-")) {
            return cleaned;
        }
        if (cleaned.startsWith("FIT") && cleaned.length() == 9) {
            return "FIT-" + cleaned.substring(3);
        }
        return "FIT-" + cleaned;
    }

    private record MemberStats(
            int streakDays,
            boolean trainedToday,
            LocalDate lastTrainedDate,
            int completed28,
            int sets28,
            BigDecimal volume28,
            BigDecimal bestLoad28
    ) {
        static MemberStats empty() {
            return new MemberStats(0, false, null, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        }
    }

    private record DuelPerformance(BigDecimal bestWeightKg, int repsAtBest, BigDecimal estimated1Rm) {
    }

    // -------------------------------------------------------------------------
    // Views
    // -------------------------------------------------------------------------

    public record SocialOverviewView(
            String myFriendCode,
            int myStreakDays,
            boolean myTrainedToday,
            List<FriendSummaryView> friends,
            List<FriendRequestView> incomingRequests,
            List<FriendRequestView> outgoingRequests,
            List<JointInviteView> jointInvites,
            List<WorkoutPostView> stories,
            List<WorkoutPostView> feedPosts,
            List<LeaderboardEntryView> leaderboard,
            List<ExerciseDuelView> exerciseDuels
    ) {
    }

    public record FriendSummaryView(
            UUID friendshipId,
            UUID userId,
            String fullName,
            String friendCode,
            String avatarUrl,
            int streakDays,
            int sharedStreakDays,
            boolean trainedToday,
            LocalDate lastTrainedDate
    ) {
    }

    public record FriendRequestView(
            UUID friendshipId,
            UUID userId,
            String fullName,
            String avatarUrl,
            boolean incoming,
            Instant createdAt
    ) {
    }

    public record UserSearchResultView(
            UUID userId,
            String fullName,
            String friendCode,
            String avatarUrl,
            String relationshipStatus,
            UUID friendshipId
    ) {
    }

    public record FriendTopExerciseView(
            UUID exerciseId,
            String exerciseName,
            String targetMuscle,
            BigDecimal bestWeightKg,
            int repsAtBest,
            BigDecimal estimated1RmKg
    ) {
    }

    public record FriendProfileView(
            UUID userId,
            String fullName,
            String friendCode,
            String avatarUrl,
            Instant memberSince,
            String fitnessLevel,
            String primaryGoal,
            String activeSplitName,
            String activeSplitType,
            Integer daysPerWeek,
            int streakDays,
            int longestStreakDays,
            int sharedStreakDays,
            boolean trainedToday,
            LocalDate lastTrainedDate,
            int totalWorkoutsCompleted,
            int completedWorkouts28d,
            BigDecimal totalVolume28dKg,
            int totalSets28d,
            List<FriendTopExerciseView> topExercises,
            List<WorkoutPostView> recentPosts
    ) {
    }

    public record JointInviteView(
            UUID id,
            UUID senderId,
            String senderName,
            String senderAvatarUrl,
            UUID receiverId,
            String receiverName,
            String receiverAvatarUrl,
            LocalDate scheduledDate,
            String mode,
            String status,
            String workoutTitle,
            String note,
            boolean incoming,
            Instant createdAt
    ) {
    }

    public record WorkoutPostView(
            UUID id,
            UUID userId,
            String authorName,
            String authorAvatarUrl,
            String postType,
            String mediaUrl,
            String caption,
            String workoutTitle,
            int streakDays,
            boolean isMine,
            String myReaction,
            Map<String, Integer> reactionCounts,
            int commentCount,
            Instant expiresAt,
            Instant createdAt
    ) {
    }

    public record PostCommentView(
            UUID id,
            UUID postId,
            UUID userId,
            String authorName,
            String authorAvatarUrl,
            String content,
            boolean isMine,
            Instant createdAt
    ) {
    }

    public record ModerationTicketView(
            UUID id,
            String protocol,
            String reasonCategory,
            String status,
            boolean hiddenForReporter,
            Instant createdAt
    ) {
    }

    public record LeaderboardEntryView(
            int rank,
            UUID userId,
            String fullName,
            String avatarUrl,
            boolean isMe,
            BigDecimal totalVolumeKg,
            int completedWorkouts28d,
            int completedSets28d,
            int streakDays,
            int sharedStreakDays,
            BigDecimal bestLoadKg
    ) {
    }

    public record ExerciseDuelView(
            UUID exerciseId,
            String exerciseName,
            String targetMuscle,
            List<ExerciseDuelParticipantView> participants
    ) {
    }

    public record ExerciseDuelParticipantView(
            UUID userId,
            String fullName,
            String avatarUrl,
            boolean isMe,
            BigDecimal bestWeightKg,
            int repsAtBest,
            BigDecimal estimated1RmKg
    ) {
    }
}
