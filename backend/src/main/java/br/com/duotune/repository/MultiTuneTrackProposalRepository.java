package br.com.duotune.repository;

import br.com.duotune.model.MultiTuneTrackProposal;
import br.com.duotune.model.enums.TrackProposalStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MultiTuneTrackProposalRepository extends JpaRepository<MultiTuneTrackProposal, Long> {
    boolean existsByGroup_IdAndTrackIdAndStatus(Long groupId, String trackId, TrackProposalStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM MultiTuneTrackProposal p WHERE p.id = :id")
    Optional<MultiTuneTrackProposal> findByIdForUpdate(@Param("id") Long id);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE MultiTuneTrackProposal p
            SET p.status = :targetStatus, p.resolvedAt = :resolvedAt
            WHERE p.id = :id AND p.status = :expectedStatus
            """)
    int transitionStatus(
            @Param("id") Long id,
            @Param("expectedStatus") TrackProposalStatus expectedStatus,
            @Param("targetStatus") TrackProposalStatus targetStatus,
            @Param("resolvedAt") Instant resolvedAt);

    @EntityGraph(attributePaths = { "proposedBy", "votes", "votes.user" })
    List<MultiTuneTrackProposal> findByGroup_IdOrderByCreatedAtDesc(Long groupId);

    @EntityGraph(attributePaths = { "proposedBy", "votes", "votes.user" })
    List<MultiTuneTrackProposal> findByGroup_IdAndStatusOrderByCreatedAtAsc(
            Long groupId, TrackProposalStatus status);
}
