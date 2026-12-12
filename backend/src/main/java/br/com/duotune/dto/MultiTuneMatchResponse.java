package br.com.duotune.dto;

import java.time.Instant;
import java.util.List;

public record MultiTuneMatchResponse(
        Long id,
        Instant calculatedAt,
        String formulaVersion,
        int participantCount,
        int comparisonCount,
        double percentage,
        double artistSimilarity,
        double trackSimilarity,
        double artistPoints,
        double trackBonus,
        List<Member> members,
        List<SharedItem> sharedArtists,
        List<SharedItem> sharedTracks) {

    public record Member(
            Long userId,
            String name,
            int plays,
            int tracks,
            int artists,
            Instant oldestPlay,
            Instant newestPlay) {}

    public record SharedItem(String id, String name, int participantCount) {}

    public record History(Long id, Instant calculatedAt, int participantCount, double percentage) {}

    public record Overview(MultiTuneMatchResponse latest, List<History> history) {}
}
