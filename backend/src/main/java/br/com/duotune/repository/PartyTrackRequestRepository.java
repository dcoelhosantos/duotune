package br.com.duotune.repository;

import br.com.duotune.model.PartyTrackRequest;
import br.com.duotune.model.enums.PartyTrackRequestStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartyTrackRequestRepository extends JpaRepository<PartyTrackRequest, Long> {
    boolean existsByPartyRoom_IdAndTrackIdAndStatus(Long partyRoomId, String trackId, PartyTrackRequestStatus status);

    List<PartyTrackRequest> findByPartyRoom_IdOrderByRequestedAtAsc(Long partyRoomId);

    List<PartyTrackRequest> findByPartyRoom_IdAndStatusOrderByRequestedAtAsc(
            Long partyRoomId, PartyTrackRequestStatus status);

    List<PartyTrackRequest> findByPartyRoom_IdAndGuestIdOrderByRequestedAtDesc(
            Long partyRoomId, UUID guestId);
}