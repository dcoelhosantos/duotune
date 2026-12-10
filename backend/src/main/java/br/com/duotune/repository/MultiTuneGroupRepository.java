package br.com.duotune.repository;

import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.enums.MultiTuneGroupStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MultiTuneGroupRepository extends JpaRepository<MultiTuneGroup, Long> {
    boolean existsByInviteCode(String inviteCode);

    @EntityGraph(attributePaths = { "members", "members.user", "createdBy" })
    Optional<MultiTuneGroup> findDetailedById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT g FROM MultiTuneGroup g WHERE g.id = :id")
    Optional<MultiTuneGroup> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT g.id FROM MultiTuneGroup g WHERE UPPER(g.inviteCode) = UPPER(:inviteCode)")
    Optional<Long> findIdByInviteCodeIgnoreCase(@Param("inviteCode") String inviteCode);

    @Query("SELECT g.id FROM MultiTuneGroup g JOIN g.members m "
            + "WHERE m.user.id = :userId AND g.status IN :statuses ORDER BY g.id DESC")
    List<Long> findGroupIdsByMemberUserIdAndStatusIn(
            @Param("userId") Long userId,
            @Param("statuses") Collection<MultiTuneGroupStatus> statuses);

    /** Retorna o grupo atual do usuário (em formação com 1–2 membros ou ativo com 3–10). */
    default Optional<MultiTuneGroup> findCurrentByMemberUserId(Long userId) {
        List<Long> ids = findGroupIdsByMemberUserIdAndStatusIn(
                userId, List.of(MultiTuneGroupStatus.FORMING, MultiTuneGroupStatus.ACTIVE));
        return ids.isEmpty() ? Optional.empty() : findDetailedById(ids.get(0));
    }

    /** Retorna o grupo MultiTune ativo do usuário (estritamente entre 3 e 10 participantes). */
    default Optional<MultiTuneGroup> findActiveByMemberUserId(Long userId) {
        List<Long> ids = findGroupIdsByMemberUserIdAndStatusIn(
                userId, List.of(MultiTuneGroupStatus.ACTIVE));
        return ids.isEmpty()
                ? Optional.empty()
                : findDetailedById(ids.get(0)).filter(MultiTuneGroup::hasValidParticipantCount);
    }
}
