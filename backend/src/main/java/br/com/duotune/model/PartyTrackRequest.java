package br.com.duotune.model;

import br.com.duotune.model.enums.PartyTrackRequestStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "party_track_requests")
public class PartyTrackRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "party_room_id", nullable = false)
    private PartyRoom partyRoom;

    @Column(name = "guest_id", nullable = false)
    private UUID guestId;

    @Column(name = "guest_name", nullable = false, length = 100)
    private String guestName;

    @Column(name = "track_id", nullable = false, length = 255)
    private String trackId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, length = 255)
    private String artist;

    @Column(name = "image_url", length = 512)
    private String imageUrl;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PartyTrackRequestStatus status = PartyTrackRequestStatus.PENDING;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt = Instant.now();

    @Column(name = "moderated_at")
    private Instant moderatedAt;

    protected PartyTrackRequest() {}

    public PartyTrackRequest(PartyRoom partyRoom, UUID guestId, String guestName, String trackId,
            String title, String artist, String imageUrl, Long durationMs) {
        this.partyRoom = partyRoom;
        this.guestId = guestId;
        this.guestName = guestName;
        this.trackId = trackId;
        this.title = title;
        this.artist = artist;
        this.imageUrl = imageUrl;
        this.durationMs = durationMs;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public PartyRoom getPartyRoom() { return partyRoom; }
    public UUID getGuestId() { return guestId; }
    public String getGuestName() { return guestName; }
    public String getTrackId() { return trackId; }
    public String getTitle() { return title; }
    public String getArtist() { return artist; }
    public String getImageUrl() { return imageUrl; }
    public Long getDurationMs() { return durationMs; }
    public void setDurationMs(Long durationMs) { this.durationMs = durationMs; }
    public void updateTrackMetadata(String title, String artist, String imageUrl, long durationMs) {
        this.title = title;
        this.artist = artist;
        this.imageUrl = imageUrl;
        this.durationMs = durationMs;
    }
    public PartyTrackRequestStatus getStatus() { return status; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getModeratedAt() { return moderatedAt; }

    public void accept() {
        this.status = PartyTrackRequestStatus.ACCEPTED;
        this.moderatedAt = Instant.now();
    }

    public void reject() {
        this.status = PartyTrackRequestStatus.REJECTED;
        this.moderatedAt = Instant.now();
    }
}