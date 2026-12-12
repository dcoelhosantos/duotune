package br.com.duotune.model;

import br.com.duotune.service.MultiTuneMatchCalculator;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "multitune_matches", indexes = @Index(
        name = "idx_multitune_match_group_date", columnList = "group_id,calculated_at"))
public class MultiTuneMatch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private MultiTuneGroup group;

    @Column(name = "calculated_at", nullable = false)
    private Instant calculatedAt;

    @Column(nullable = false)
    private String formulaVersion;

    @Column(name = "participant_count", nullable = false)
    private int participantCount;

    @Column(name = "comparison_count", nullable = false)
    private int comparisonCount;

    @Column(nullable = false)
    private double percentage;

    @Column(nullable = false)
    private double artistSimilarity;

    @Column(nullable = false)
    private double trackSimilarity;

    @Column(nullable = false)
    private double artistPoints;

    @Column(nullable = false)
    private double trackBonus;

    @BatchSize(size = 50)
    @OneToMany(mappedBy = "match", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MultiTuneMatchListeningEntry> entries = new ArrayList<>();

    protected MultiTuneMatch() {}

    public MultiTuneMatch(MultiTuneGroup group, MultiTuneMatchCalculator.Score score) {
        this.group = group;
        calculatedAt = Instant.now();
        formulaVersion = MultiTuneMatchCalculator.VERSION;
        participantCount = score.participantCount();
        comparisonCount = score.comparisonCount();
        percentage = score.percentage();
        artistSimilarity = score.artistSimilarity();
        trackSimilarity = score.trackSimilarity();
        artistPoints = score.artistPoints();
        trackBonus = score.trackBonus();
    }

    public Long getId() { return id; }
    public MultiTuneGroup getGroup() { return group; }
    public Instant getCalculatedAt() { return calculatedAt; }
    public String getFormulaVersion() { return formulaVersion; }
    public int getParticipantCount() { return participantCount; }
    public int getComparisonCount() { return comparisonCount; }
    public double getPercentage() { return percentage; }
    public double getArtistSimilarity() { return artistSimilarity; }
    public double getTrackSimilarity() { return trackSimilarity; }
    public double getArtistPoints() { return artistPoints; }
    public double getTrackBonus() { return trackBonus; }
    public List<MultiTuneMatchListeningEntry> getEntries() { return entries; }
}
