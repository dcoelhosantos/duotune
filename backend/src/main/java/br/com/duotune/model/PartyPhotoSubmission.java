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
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "party_photo_submissions")
public class PartyPhotoSubmission {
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

    @Column(name = "image_data", nullable = false, columnDefinition = "TEXT")
    private String imageData;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt = Instant.now();

    @Column(nullable = false)
    private boolean approved;

    protected PartyPhotoSubmission() {}

    public PartyPhotoSubmission(PartyRoom partyRoom, UUID guestId, String guestName, String imageData) {
        this.partyRoom = partyRoom;
        this.guestId = guestId;
        this.guestName = guestName;
        this.imageData = imageData;
    }

    public Long getId() { return id; }
    public PartyRoom getPartyRoom() { return partyRoom; }
    public UUID getGuestId() { return guestId; }
    public String getGuestName() { return guestName; }
    public String getImageData() { return imageData; }
    public Instant getSubmittedAt() { return submittedAt; }
    public boolean isApproved() { return approved; }

    public void approve() {
        this.approved = true;
    }
}
