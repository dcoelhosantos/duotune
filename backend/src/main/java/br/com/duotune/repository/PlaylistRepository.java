package br.com.duotune.repository;

import br.com.duotune.model.Playlist;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlaylistRepository extends JpaRepository<Playlist, Long> {
    @EntityGraph(attributePaths = "user")
    List<Playlist> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = "user")
    List<Playlist> findAllByUserIdAndIsPublicOrderByCreatedAtDesc(Long userId, Boolean isPublic);

    @EntityGraph(attributePaths = "user")
    List<Playlist> findAllByUserIdInAndIsPublicTrueOrderByCreatedAtDesc(Collection<Long> userIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Playlist p WHERE p.id = :id")
    Optional<Playlist> findByIdAndLock(@Param("id") Long id);
}