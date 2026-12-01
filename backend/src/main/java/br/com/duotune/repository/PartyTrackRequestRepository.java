package br.com.duotune.repository;

import br.com.duotune.model.PartyTrackRequest;
import br.com.duotune.model.enums.PartyTrackRequestStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PartyTrackRequestRepository extends JpaRepository<PartyTrackRequest, Long> {
    boolean existsByPartyRoom_IdAndTrackIdAndStatus(Long partyRoomId, String trackId, PartyTrackRequestStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PartyTrackRequest r WHERE r.id = :id")
    Optional<PartyTrackRequest> findByIdForUpdate(@Param("id") Long id);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE PartyTrackRequest r
            SET r.status = :targetStatus, r.moderatedAt = :moderatedAt
            WHERE r.id = :id AND r.status = :expectedStatus
            """)
    int transitionStatus(
            @Param("id") Long id,
            @Param("expectedStatus") PartyTrackRequestStatus expectedStatus,
            @Param("targetStatus") PartyTrackRequestStatus targetStatus,
            @Param("moderatedAt") Instant moderatedAt);

    List<PartyTrackRequest> findByPartyRoom_IdOrderByRequestedAtAsc(Long partyRoomId);

    List<PartyTrackRequest> findByPartyRoom_IdAndStatusOrderByRequestedAtAsc(
            Long partyRoomId, PartyTrackRequestStatus status);

    List<PartyTrackRequest> findByPartyRoom_IdAndGuestIdOrderByRequestedAtDesc(
            Long partyRoomId, UUID guestId);
}