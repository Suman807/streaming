package com.sb.video.streaming.repository;

import com.sb.video.streaming.model.User;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    public Optional<User> findByUsername(String username);

    @Query("""
            SELECT u FROM User u
            WHERE u.id <> :excludedId AND (cast(:afterId as uuid) IS NULL OR u.id > :afterId)
            ORDER BY u.id ASC
            """)
    List<User> findUserPage(@Param("excludedId") UUID excludedId, @Param("afterId") UUID afterId, Pageable pageable);
}
