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

@Entity
@Table(name = "multitune_memory_photos")
public class MultiTuneMemoryPhoto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "album_id", nullable = false)
    private MultiTuneMemoryAlbum album;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_by_user_id", nullable = false)
    private User uploadedBy;

    @Column(name = "image_data", nullable = false, columnDefinition = "text")
    private String imageData;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected MultiTuneMemoryPhoto() {}

    public MultiTuneMemoryPhoto(MultiTuneMemoryAlbum album, User uploadedBy, String imageData, Instant createdAt) {
        this.album = album;
        this.uploadedBy = uploadedBy;
        this.imageData = imageData;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public MultiTuneMemoryAlbum getAlbum() { return album; }
    public User getUploadedBy() { return uploadedBy; }
    public String getImageData() { return imageData; }
    public Instant getCreatedAt() { return createdAt; }
}
