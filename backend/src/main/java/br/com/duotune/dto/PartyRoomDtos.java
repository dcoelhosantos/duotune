package br.com.duotune.dto;

import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class PartyRoomDtos {
    private PartyRoomDtos() {}

    public record RoomInfo(Long id, String joinCode, boolean active, Instant startedAt, Instant closedAt,
                           Long finalPlaylistId, int playedTracksCount) {}

    public record CloseRoomRequest(
            @Size(max = 100, message = "O nome da playlist deve ter no máximo 100 caracteres.")
            String playlistName) {}

    public record CloseRoomResponse(RoomInfo party, PlaylistResponse finalPlaylist, int playedTracksCount,
                                    int approvedPhotosCount) {}
}
