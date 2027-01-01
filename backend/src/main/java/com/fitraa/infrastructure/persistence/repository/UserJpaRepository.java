package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.UserJpaEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserJpaRepository extends JpaRepository<UserJpaEntity, UUID> {

    Optional<UserJpaEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<UserJpaEntity> findByFriendCodeIgnoreCase(String friendCode);

    boolean existsByFriendCodeIgnoreCase(String friendCode);

    @Query("SELECT u FROM UserJpaEntity u WHERE u.id <> :excludeUserId AND (LOWER(u.fullName) LIKE LOWER(CONCAT('%', :escapedLike, '%')) ESCAPE '\\' OR UPPER(u.friendCode) = UPPER(:q) OR UPPER(u.friendCode) = UPPER(CONCAT('FIT-', :q))) ORDER BY u.fullName ASC")
    List<UserJpaEntity> searchDiscoverableUsers(
            @Param("excludeUserId") UUID excludeUserId,
            @Param("q") String query,
            @Param("escapedLike") String escapedLike,
            Pageable pageable
    );
}
