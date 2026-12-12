package br.com.duotune.repository;

import br.com.duotune.model.MultiTuneTrackVote;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MultiTuneTrackVoteRepository extends JpaRepository<MultiTuneTrackVote, Long> {
    Optional<MultiTuneTrackVote> findByProposal_IdAndUser_Id(Long proposalId, Long userId);

    @EntityGraph(attributePaths = { "user" })
    List<MultiTuneTrackVote> findByProposal_Id(Long proposalId);
}
