package br.com.duotune.dto;

import java.time.Instant;

public final class PartyRoomDtos {
    private PartyRoomDtos() {}

    public record RoomInfo(Long id, String joinCode, boolean active, Instant startedAt, Instant closedAt) {}
}
