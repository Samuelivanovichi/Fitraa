package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.FriendshipJpaEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FriendshipJpaRepository extends JpaRepository<FriendshipJpaEntity, UUID> {

    @Query("SELECT f FROM FriendshipJpaEntity f WHERE f.requesterId = :userId OR f.addresseeId = :userId ORDER BY f.updatedAt DESC")
    List<FriendshipJpaEntity> findAllInvolving(@Param("userId") UUID userId);

    @Query("SELECT f FROM FriendshipJpaEntity f WHERE (f.requesterId = :userId OR f.addresseeId = :userId) AND f.status = 'ACCEPTED' ORDER BY f.sharedStreakDays DESC, f.updatedAt DESC")
    List<FriendshipJpaEntity> findAcceptedInvolving(@Param("userId") UUID userId);

    @Query("SELECT f FROM FriendshipJpaEntity f WHERE (f.requesterId = :a AND f.addresseeId = :b) OR (f.requesterId = :b AND f.addresseeId = :a)")
    Optional<FriendshipJpaEntity> findBetween(@Param("a") UUID a, @Param("b") UUID b);
}
