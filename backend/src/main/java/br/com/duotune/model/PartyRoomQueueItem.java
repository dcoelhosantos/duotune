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

@Entity
@Table(name = "party_room_queue_items")
public class PartyRoomQueueItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "party_room_id", nullable = false)
    private PartyRoom partyRoom;

    @Column(nullable = false)
    private int position;

    @Column(name = "entry_id", nullable = false, length = 36)
    private String entryId;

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

    @Column(name = "added_by_user_id")
    private Long addedByUserId;

    protected PartyRoomQueueItem() {}

    public PartyRoomQueueItem(PartyRoom partyRoom, int position, String entryId, String trackId,
            String title, String artist, String imageUrl, long durationMs, Long addedByUserId) {
        this.partyRoom = partyRoom;
        this.position = position;
        this.entryId = entryId;
        this.trackId = trackId;
        this.title = title;
        this.artist = artist;
        this.imageUrl = imageUrl;
        this.durationMs = durationMs;
        this.addedByUserId = addedByUserId;
    }

    public int getPosition() { return position; }
    public String getEntryId() { return entryId; }
    public String getTrackId() { return trackId; }
    public String getTitle() { return title; }
    public String getArtist() { return artist; }
    public String getImageUrl() { return imageUrl; }
    public long getDurationMs() { return durationMs; }
    public Long getAddedByUserId() { return addedByUserId; }
    public void setPartyRoom(PartyRoom partyRoom) { this.partyRoom = partyRoom; }
}
