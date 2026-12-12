package br.com.duotune.service;

import br.com.duotune.dto.RecentPlay;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MultiTuneMatchCalculatorTest {
    private RecentPlay play(String track, String artist) {
        return new RecentPlay(track, track, Instant.EPOCH, Map.of(artist, artist));
    }

    @Test void collectiveScoreIsTheAverageOfEveryPair() {
        var histories = List.of(
                List.of(play("track-a", "artist-shared")),
                List.of(play("track-b", "artist-shared")),
                List.of(play("track-c", "artist-other")));

        var score = MultiTuneMatchCalculator.calculate(histories);

        assertEquals(26.7, score.percentage());
        assertEquals(33.3, score.artistSimilarity());
        assertEquals(3, score.participantCount());
        assertEquals(3, score.comparisonCount());
    }

    @Test void supportsEveryGroupSizeFromThreeThroughTenAndCountsAllPairs() {
        for (int participantCount = 3; participantCount <= 10; participantCount++) {
            List<List<RecentPlay>> histories = new ArrayList<>();
            for (int participant = 0; participant < participantCount; participant++) {
                histories.add(List.of(play("shared-track", "shared-artist")));
            }

            var score = MultiTuneMatchCalculator.calculate(histories);

            assertEquals(participantCount, score.participantCount());
            assertEquals(participantCount * (participantCount - 1) / 2, score.comparisonCount());
            assertEquals(100, score.percentage());
        }
    }

    @Test void rejectsGroupsBelowThreeOrAboveTenParticipants() {
        var history = List.of(play("track", "artist"));
        assertThrows(IllegalArgumentException.class,
                () -> MultiTuneMatchCalculator.calculate(List.of(history, history)));

        List<List<RecentPlay>> elevenHistories = new ArrayList<>();
        for (int participant = 0; participant < 11; participant++) elevenHistories.add(history);
        assertThrows(IllegalArgumentException.class,
                () -> MultiTuneMatchCalculator.calculate(elevenHistories));
    }

    @Test void rejectsAnEmptyParticipantHistory() {
        var history = List.of(play("track", "artist"));
        assertThrows(IllegalArgumentException.class,
                () -> MultiTuneMatchCalculator.calculate(List.of(history, List.of(), history)));
    }
}
