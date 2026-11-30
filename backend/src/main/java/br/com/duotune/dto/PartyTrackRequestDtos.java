package br.com.duotune.dto;

import br.com.duotune.dto.RoomDtos.QueueEntry;
import br.com.duotune.model.enums.PartyTrackRequestStatus;
import br.com.duotune.port.music.TrackCatalog;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class PartyTrackRequestDtos {
    private PartyTrackRequestDtos() {}

    public record CreateTrackRequest(
            @NotBlank(message = "Informe a música que deseja sugerir.")
            @Size(max = 255, message = "Identificador da música inválido.")
            String trackId,
            @NotBlank(message = "Informe o título da música.")
            @Size(max = 255, message = "O título da música é muito longo.")
            String title,
            @NotBlank(message = "Informe o artista da música.")
            @Size(max = 255, message = "O nome do artista é muito longo.")
            String artist,
            @Size(max = 512, message = "A URL da capa é inválida.")
            String imageUrl) {}

    public record TrackRequestInfo(
            Long id,
            Long partyId,
            UUID guestId,
            String guestName,
            String trackId,
            String title,
            String artist,
            String imageUrl,
            Long durationMs,
            PartyTrackRequestStatus status,
            Instant requestedAt,
            Instant moderatedAt) {}

    public record GuestRoomView(
            Long partyId,
            String partyCode,
            boolean playing,
            long positionMs,
            TrackCatalog.Track currentTrack,
            List<QueueEntry> queue) {}
}