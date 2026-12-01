package br.com.duotune.model;

import jakarta.persistence.Column;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "party_rooms")
public class PartyRoom {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dj_user_id", nullable = false)
    private User dj;

    @Column(name = "join_code", nullable = false, unique = true, length = 64)
    private String joinCode;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt = Instant.now();

    @Column(name = "closed_at")
    private Instant closedAt;

    @OneToMany(mappedBy = "partyRoom", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<PartyRoomQueueItem> queueItems = new ArrayList<>();

    @Column(nullable = false)
    private boolean playing;

    @Column(name = "position_ms", nullable = false)
    private long positionMs;

    @Column(name = "playback_updated_at_ms", nullable = false)
    private long playbackUpdatedAtMs = System.currentTimeMillis();

    @Column(name = "playback_revision", nullable = false)
    private long playbackRevision;

    @Column(name = "final_playlist_id")
    private Long finalPlaylistId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getDj() { return dj; }
    public void setDj(User dj) { this.dj = dj; }
    public String getJoinCode() { return joinCode; }
    public void setJoinCode(String joinCode) { this.joinCode = joinCode; }
    public boolean isActive() { return active; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getClosedAt() { return closedAt; }
    public List<PartyRoomQueueItem> getQueueItems() { return queueItems; }
    public boolean isPlaying() { return playing; }
    public long getPositionMs() { return positionMs; }
    public long getPlaybackUpdatedAtMs() { return playbackUpdatedAtMs; }
    public long getPlaybackRevision() { return playbackRevision; }
    public Long getFinalPlaylistId() { return finalPlaylistId; }
    public void setFinalPlaylistId(Long finalPlaylistId) { this.finalPlaylistId = finalPlaylistId; }

    public void replaceQueueItems(List<PartyRoomQueueItem> items) {
        queueItems.clear();
        items.forEach(item -> item.setPartyRoom(this));
        queueItems.addAll(items);
    }

    public void appendQueueItem(PartyRoomQueueItem item) {
        item.setPartyRoom(this);
        queueItems.add(item);
    }

    public void setPlaybackState(boolean playing, long positionMs, long updatedAtMs,
                                 long playbackRevision) {
        this.playing = playing;
        this.positionMs = positionMs;
        this.playbackUpdatedAtMs = updatedAtMs;
        this.playbackRevision = playbackRevision;
    }

    public void close() {
        active = false;
        closedAt = Instant.now();
        playing = false;
    }
}
