package br.com.duotune.repository;

import br.com.duotune.model.PartyRoomPlayedTrack;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartyRoomPlayedTrackRepository extends JpaRepository<PartyRoomPlayedTrack, Long> {
    List<PartyRoomPlayedTrack> findAllByPartyRoom_IdOrderByPositionAsc(Long partyRoomId);

    int countByPartyRoom_Id(Long partyRoomId);
}
