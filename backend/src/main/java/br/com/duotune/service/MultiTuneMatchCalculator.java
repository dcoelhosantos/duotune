package br.com.duotune.service;

import br.com.duotune.dto.RecentPlay;
import br.com.duotune.model.MultiTuneGroup;
import java.util.List;

/**
 * Calcula o match coletivo pela média dos matches DuoTune de cada par do grupo.
 * Assim, a nota mantém a escala de 0 a 100 do DuoTune e cada dupla tem o mesmo peso.
 */
public final class MultiTuneMatchCalculator {
    public static final String VERSION = "average-pairwise-artists-80-tracks-bonus-v1";

    private MultiTuneMatchCalculator() {}

    public record Score(
            double percentage,
            double artistSimilarity,
            double trackSimilarity,
            double artistPoints,
            double trackBonus,
            int participantCount,
            int comparisonCount) {}

    public static Score calculate(List<List<RecentPlay>> histories) {
        if (histories == null || histories.size() < MultiTuneGroup.MIN_PARTICIPANTS
                || histories.size() > MultiTuneGroup.MAX_PARTICIPANTS) {
            throw new IllegalArgumentException("O match coletivo exige de 3 a 10 históricos.");
        }
        if (histories.stream().anyMatch(history -> history == null || history.isEmpty())) {
            throw new IllegalArgumentException("Cada participante precisa ter músicas no histórico recente.");
        }

        double percentage = 0;
        double artists = 0;
        double tracks = 0;
        double artistPoints = 0;
        double trackBonus = 0;
        int comparisons = 0;

        for (int first = 0; first < histories.size(); first++) {
            for (int second = first + 1; second < histories.size(); second++) {
                MatchCalculator.Score pair = MatchCalculator.calculate(histories.get(first), histories.get(second));
                percentage += pair.percentage();
                artists += pair.artistSimilarity();
                tracks += pair.trackSimilarity();
                artistPoints += pair.artistPoints();
                trackBonus += pair.trackBonus();
                comparisons++;
            }
        }

        return new Score(
                average(percentage, comparisons),
                average(artists, comparisons),
                average(tracks, comparisons),
                average(artistPoints, comparisons),
                average(trackBonus, comparisons),
                histories.size(),
                comparisons);
    }

    private static double average(double sum, int count) {
        return Math.round((sum / count) * 10) / 10.0;
    }
}
