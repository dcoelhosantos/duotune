package br.com.duotune.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class PartyGuestDtos {
    private PartyGuestDtos() {}

    public record JoinRequest(
            @NotBlank(message = "Informe o código da festa.")
            @Size(max = 64, message = "O código da festa é inválido.")
            String partyCode,
            @NotBlank(message = "Informe o nome que será exibido na festa.")
            @Size(min = 2, max = 100, message = "O nome deve ter entre 2 e 100 caracteres.")
            String displayName) {}

    public record SessionResponse(String accessToken, UUID guestId, String displayName,
                                  Long partyId, String partyCode, Instant joinedAt) {}

    public record SessionInfo(UUID guestId, String displayName,
                              Long partyId, String partyCode, Instant joinedAt) {}
}
