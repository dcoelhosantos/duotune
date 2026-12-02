package br.com.duotune.repository;

import br.com.duotune.model.PartyPhotoSubmission;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PartyPhotoSubmissionRepository extends JpaRepository<PartyPhotoSubmission, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT photo FROM PartyPhotoSubmission photo WHERE photo.id = :id")
    Optional<PartyPhotoSubmission> findByIdForUpdate(@Param("id") Long id);

    List<PartyPhotoSubmission> findByPartyRoom_IdAndApprovedFalseOrderBySubmittedAtAsc(Long partyRoomId);

    List<PartyPhotoSubmission> findByPartyRoom_IdAndApprovedTrueOrderBySubmittedAtAsc(Long partyRoomId);

    long countByPartyRoom_IdAndApprovedTrue(Long partyRoomId);

    @Modifying
    @Query("DELETE FROM PartyPhotoSubmission photo WHERE photo.partyRoom.id = :partyId AND photo.approved = false")
    int deletePendingForParty(@Param("partyId") Long partyId);
}
