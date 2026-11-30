package br.com.duotune.instance.partytune;

import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.framework.model.ParticipantRole;
import br.com.duotune.framework.policy.MusicRoomPolicy;
import java.util.Objects;
import java.util.Set;

/** No PartyTune, somente o DJ gerencia a fila e controla a reprodução. */
public class PartyTuneMusicRoomPolicy implements MusicRoomPolicy {
    @Override
    public boolean canManageQueue(ParticipantGroup group, Long accountId) {
        return isHost(group, accountId);
    }

    @Override
    public boolean canEnablePlayback(ParticipantGroup group, Long accountId) {
        return isHost(group, accountId);
    }

    @Override
    public boolean canControlPlayback(ParticipantGroup group, Long accountId) {
        return isHost(group, accountId);
    }

    @Override
    public boolean canStartPlayback(ParticipantGroup group, Set<Long> readyAccountIds) {
        return group.participants().stream()
                .filter(participant -> participant.role() == ParticipantRole.HOST)
                .map(participant -> participant.accountId())
                .filter(Objects::nonNull)
                .anyMatch(readyAccountIds::contains);
    }

    @Override
    public String queuePermissionDeniedMessage() {
        return "Somente o DJ pode gerenciar a fila desta festa.";
    }

    @Override
    public String playbackPermissionDeniedMessage() {
        return "Somente o DJ pode habilitar ou controlar a reprodução desta festa.";
    }

    @Override
    public String playbackUnavailableMessage() {
        return "O DJ precisa conectar o Spotify Premium para reproduzir as músicas da festa.";
    }

    private boolean isHost(ParticipantGroup group, Long accountId) {
        if (accountId == null) return false;
        return group.participants().stream()
                .anyMatch(participant -> participant.role() == ParticipantRole.HOST
                        && Objects.equals(participant.accountId(), accountId));
    }
}
