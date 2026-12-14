package com.sb.video.streaming.repository;

import com.sb.video.streaming.model.RefreshToken;
import org.jspecify.annotations.NonNull;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
    @NonNull Optional<RefreshToken> findById(@NonNull UUID id);
    Optional<RefreshToken> findByJti(@NonNull String jti);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE from RefreshToken rf WHERE rf.user.id = :userId")
    void deleteAllByUserId(@NonNull @Param("userId") UUID userId);
}
