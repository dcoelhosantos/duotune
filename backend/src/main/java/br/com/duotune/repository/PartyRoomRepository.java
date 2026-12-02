package br.com.duotune.repository;

import br.com.duotune.model.PartyRoom;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartyRoomRepository extends JpaRepository<PartyRoom, Long> {
    Optional<PartyRoom> findByJoinCodeIgnoreCaseAndActiveTrue(String joinCode);

    Optional<PartyRoom> findByDj_IdAndActiveTrue(Long djId);

    List<PartyRoom> findByDj_IdAndActiveFalseOrderByClosedAtDesc(Long djId);

    boolean existsByDj_IdAndActiveTrue(Long djId);

    boolean existsByJoinCode(String joinCode);

    @EntityGraph(attributePaths = "queueItems")
    Optional<PartyRoom> findDetailedById(Long id);
}
