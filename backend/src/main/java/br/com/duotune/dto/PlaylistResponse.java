package br.com.duotune.dto;

import java.time.OffsetDateTime;

import br.com.duotune.model.Playlist;

public record PlaylistResponse(
        Long id,
        String name,
        Boolean isFusion,
        Boolean isPublic,
        OffsetDateTime createdAt,
        String coverImageUrl,
        Long ownerId,
        String ownerName) {

    public static PlaylistResponse fromEntity(Playlist p) {
        return fromEntity(p, null);
    }

    public static PlaylistResponse fromEntity(Playlist p, String coverImageUrl) {
        Long ownerId = p.getUser() == null ? null : p.getUser().getId();
        String ownerName = p.getUser() == null ? null : p.getUser().getName();
        Boolean isPublic = p.getIsPublic() == null ? Boolean.TRUE : p.getIsPublic();
        return new PlaylistResponse(
                p.getId(),
                p.getName(),
                p.getIsFusion(),
                isPublic,
                p.getCreatedAt(),
                coverImageUrl,
                ownerId,
                ownerName);
    }
}