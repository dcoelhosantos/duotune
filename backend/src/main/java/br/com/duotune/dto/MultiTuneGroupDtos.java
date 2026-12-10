package br.com.duotune.dto;

import br.com.duotune.model.enums.MultiTuneGroupStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class MultiTuneGroupDtos {
    private MultiTuneGroupDtos() {}

    public record CreateGroupRequest(
            @NotBlank(message = "Informe o nome do grupo.")
            @Size(min = 2, max = 100, message = "O nome do grupo deve ter entre 2 e 100 caracteres.")
            String name) {}

    public record JoinGroupRequest(
            @NotBlank(message = "Informe o código de convite do grupo.")
            @Size(max = 64, message = "Código de convite inválido.")
            String inviteCode) {}

    public record GroupMemberInfo(
            Long userId,
            String name,
            String profileImageUrl,
            Instant joinedAt,
            boolean creator) {}

    public record GroupInfo(
            Long id,
            String name,
            MultiTuneGroupStatus status,
            boolean ready,
            int minParticipants,
            int maxParticipants,
            int participantsCount,
            String inviteCode,
            Instant inviteExpiresAt,
            boolean inviteExpired,
            Instant createdAt,
            Instant activatedAt,
            Instant closedAt,
            Long createdByUserId,
            List<GroupMemberInfo> participants) {}

    public record InviteCodeResponse(
            Long groupId,
            String inviteCode,
            Instant inviteExpiresAt) {}
}
