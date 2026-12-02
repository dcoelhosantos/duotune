package br.com.duotune.dto;

import java.time.Instant;
import java.util.List;

public final class PartyPhotoDtos {
    private PartyPhotoDtos() {}

    public record PhotoInfo(Long id, String guestName, String imageData, Instant submittedAt) {}

    public record AlbumSummary(Long partyId, String title, String partyCode,
                               Instant startedAt, Instant closedAt, long photoCount) {}

    public record AlbumDetails(AlbumSummary album, List<PhotoInfo> photos) {}
}
