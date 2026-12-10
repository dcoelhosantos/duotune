package br.com.duotune.repository;

import br.com.duotune.model.MultiTuneGroupMember;
import br.com.duotune.model.enums.MultiTuneGroupStatus;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MultiTuneGroupMemberRepository extends JpaRepository<MultiTuneGroupMember, Long> {
    @EntityGraph(attributePaths = "user")
    List<MultiTuneGroupMember> findAllByGroup_IdOrderByJoinedAtAscIdAsc(Long groupId);

    boolean existsByGroup_IdAndUser_Id(Long groupId, Long userId);

    boolean existsByUser_IdAndGroup_StatusIn(Long userId, Collection<MultiTuneGroupStatus> statuses);

    long countByGroup_Id(Long groupId);
}
