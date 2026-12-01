package br.com.duotune.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "party_room_played_tracks", uniqueConstraints = {
        @UniqueConstraint(columnNames = { "party_room_id", "track_id" })
})
public class PartyRoomPlayedTrack {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "party_room_id", nullable = false)
    private PartyRoom partyRoom;

    @Column(nullable = false)
    private int position;

    @Column(name = "track_id", nullable = false, length = 255)
    private String trackId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, length = 255)
    private String artist;

    @Column(name = "image_url", length = 512)
    private String imageUrl;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "played_at", nullable = false)
    private Instant playedAt = Instant.now();

    protected PartyRoomPlayedTrack() {}

    public PartyRoomPlayedTrack(PartyRoom partyRoom, int position, String trackId,
            String title, String artist, String imageUrl, long durationMs) {
        this.partyRoom = partyRoom;
        this.position = position;
        this.trackId = trackId;
        this.title = title;
        this.artist = artist;
        this.imageUrl = imageUrl;
        this.durationMs = durationMs;
    }

    public Long getId() { return id; }
    public PartyRoom getPartyRoom() { return partyRoom; }
    public int getPosition() { return position; }
    public String getTrackId() { return trackId; }
    public String getTitle() { return title; }
    public String getArtist() { return artist; }
    public String getImageUrl() { return imageUrl; }
    public long getDurationMs() { return durationMs; }
    public Instant getPlayedAt() { return playedAt; }
}
