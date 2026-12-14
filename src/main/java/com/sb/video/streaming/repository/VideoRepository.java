package com.sb.video.streaming.repository;

import com.sb.video.streaming.model.User;
import com.sb.video.streaming.model.Video;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VideoRepository extends JpaRepository<Video, UUID> {
    Optional<Video> findByTitle(String title);

    @Query("SELECT v from Video v WHERE v.user.id = :userId")
    List<Video> findByUserId(@Param("userId") UUID userId);

    // Flush pending entity changes before executing bulk DELETE,
    // then clear Hibernate's 1st-level cache to avoid stale Video references
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE from Video v WHERE v.user.id = :userId")
    void deleteByUserId(@Param("userId") UUID userId);

    @Query("SELECT v.cloudinary.publicId from Video v WHERE v.user.id = :userId AND v.cloudinary.publicId IS NOT NULL")
    List<String> findPublicIdsByUserId(@Param("userId") UUID userId);
}
