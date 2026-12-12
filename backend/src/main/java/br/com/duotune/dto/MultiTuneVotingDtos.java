package br.com.duotune.dto;

import br.com.duotune.model.enums.TrackProposalStatus;
import br.com.duotune.model.enums.TrackVoteChoice;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public final class MultiTuneVotingDtos {
    private MultiTuneVotingDtos() {}

    public record CreateTrackProposalRequest(
            @NotBlank(message = "Selecione uma música para sugerir na votação.") String trackId) {}

    public record CastTrackVoteRequest(
            @NotNull(message = "Informe seu voto (APPROVE ou REJECT).") TrackVoteChoice choice) {}

    public record TrackProposalInfo(
            Long id,
            Long groupId,
            Long proposedByUserId,
            String proposedByName,
            String trackId,
            String title,
            String artist,
            String imageUrl,
            Long durationMs,
            TrackProposalStatus status,
            int approveCount,
            int rejectCount,
            int onlineCount,
            int requiredVotes,
            TrackVoteChoice myVote,
            Instant createdAt,
            Instant resolvedAt) {}
}
