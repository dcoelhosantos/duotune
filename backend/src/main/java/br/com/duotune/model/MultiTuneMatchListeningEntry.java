package br.com.duotune.model;

import br.com.duotune.dto.RecentPlay;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.BatchSize;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** Uma reprodução de um participante preservada na amostra do cálculo coletivo. */
@Entity
@Table(name = "multitune_match_listening_entries", uniqueConstraints = @UniqueConstraint(
        columnNames = { "match_id", "user_id", "track_id", "played_at" }))
public class MultiTuneMatchListeningEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private MultiTuneMatch match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "track_id", nullable = false)
    private String trackId;

    @Column(nullable = false, columnDefinition = "text")
    private String trackName;

    @Column(name = "played_at", nullable = false)
    private Instant playedAt;

    @BatchSize(size = 50)
    @ElementCollection
    @CollectionTable(name = "multitune_match_entry_artists", joinColumns = @JoinColumn(name = "entry_id"))
    @MapKeyColumn(name = "artist_id")
    @Column(name = "artist_name", columnDefinition = "text")
    private Map<String, String> artists = new HashMap<>();

    protected MultiTuneMatchListeningEntry() {}

    public MultiTuneMatchListeningEntry(MultiTuneMatch match, User user, RecentPlay play) {
        this.match = match;
        this.user = user;
        trackId = play.trackId();
        trackName = play.trackName();
        playedAt = play.playedAt();
        artists.putAll(play.artists());
    }

    public User getUser() { return user; }
    public RecentPlay toPlay() { return new RecentPlay(trackId, trackName, playedAt, Map.copyOf(artists)); }
}
