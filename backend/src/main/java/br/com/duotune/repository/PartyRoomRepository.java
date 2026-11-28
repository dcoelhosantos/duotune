package br.com.duotune.repository;

import br.com.duotune.model.PartyRoom;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartyRoomRepository extends JpaRepository<PartyRoom, Long> {
    Optional<PartyRoom> findByJoinCodeIgnoreCaseAndActiveTrue(String joinCode);

    Optional<PartyRoom> findByDj_IdAndActiveTrue(Long djId);
}
