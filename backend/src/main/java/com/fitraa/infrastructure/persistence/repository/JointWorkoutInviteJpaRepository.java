package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.JointWorkoutInviteJpaEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JointWorkoutInviteJpaRepository extends JpaRepository<JointWorkoutInviteJpaEntity, UUID> {

    @Query("SELECT j FROM JointWorkoutInviteJpaEntity j WHERE (j.senderId = :userId OR j.receiverId = :userId) AND j.scheduledDate >= :since ORDER BY j.createdAt DESC")
    List<JointWorkoutInviteJpaEntity> findRecentInvolving(@Param("userId") UUID userId, @Param("since") LocalDate since);

    @Query("SELECT j FROM JointWorkoutInviteJpaEntity j WHERE (j.senderId = :userId OR j.receiverId = :userId) AND j.scheduledDate = :date AND j.status = 'ACCEPTED'")
    List<JointWorkoutInviteJpaEntity> findAcceptedForUserOnDate(@Param("userId") UUID userId, @Param("date") LocalDate date);
}
