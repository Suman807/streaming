package com.sb.video.streaming.repository;

import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VideoRepository extends JpaRepository<Video, UUID> {
    Optional<Video> findByTitle(String title);

    @Query("SELECT v from Video v WHERE v.user.id = :userId")
    List<Video> findByUserId(@Param("userId") UUID userId);

    @Query("""
            SELECT v FROM Video v
            WHERE (cast(:ownerId as uuid) IS NULL OR v.user.id = :ownerId)
              AND (cast(:afterId as uuid) IS NULL
                OR (cast(:afterDate as date) IS NOT NULL AND (v.uploadDate < :afterDate OR v.uploadDate IS NULL))
                OR (v.uploadDate IS NOT DISTINCT FROM :afterDate AND v.id < :afterId))
            ORDER BY v.uploadDate DESC NULLS LAST, v.id DESC
            """)
    List<Video> findVideoPage(@Param("ownerId") UUID ownerId, @Param("afterDate") LocalDate afterDate,
                              @Param("afterId") UUID afterId, Pageable pageable);

    // Flush pending entity changes before executing bulk DELETE,
    // then clear Hibernate's 1st-level cache to avoid stale Video references
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE from Video v WHERE v.user.id = :userId")
    void deleteByUserId(@Param("userId") UUID userId);

    @Query("SELECT v.cloudinary.publicId from Video v WHERE v.user.id = :userId AND v.cloudinary.publicId IS NOT NULL")
    List<String> findPublicIdsByUserId(@Param("userId") UUID userId);
}
