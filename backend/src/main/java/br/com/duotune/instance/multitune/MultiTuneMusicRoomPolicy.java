package br.com.duotune.instance.multitune;

import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.framework.policy.MusicRoomPolicy;
import java.util.Objects;
import java.util.Set;

/** No MultiTune, a fila é decidida por votação e a reprodução exige pelo menos 2 membros prontos. */
public class MultiTuneMusicRoomPolicy implements MusicRoomPolicy {
    private static final int MIN_READY_PARTICIPANTS = 2;

    @Override
    public boolean canManageQueue(ParticipantGroup group, Long accountId) {
        return false;
    }

    @Override
    public boolean canEnablePlayback(ParticipantGroup group, Long accountId) {
        return isMember(group, accountId);
    }

    @Override
    public boolean canControlPlayback(ParticipantGroup group, Long accountId) {
        return isMember(group, accountId);
    }

    @Override
    public boolean canStartPlayback(ParticipantGroup group, Set<Long> readyAccountIds) {
        if (group == null || group.participants() == null
                || readyAccountIds == null || readyAccountIds.isEmpty()) {
            return false;
        }
        long readyMembers = group.participants().stream()
                .map(participant -> participant.accountId())
                .filter(Objects::nonNull)
                .distinct()
                .filter(readyAccountIds::contains)
                .count();
        return readyMembers >= MIN_READY_PARTICIPANTS;
    }

    @Override
    public String queuePermissionDeniedMessage() {
        return "No MultiTune, as músicas entram na fila por votação do grupo.";
    }

    @Override
    public String playbackPermissionDeniedMessage() {
        return "Você precisa fazer parte do grupo para controlar a reprodução desta sala.";
    }

    @Override
    public String playbackUnavailableMessage() {
        return "Pelo menos 2 participantes do grupo precisam estar na sala com seus players Spotify Premium disponíveis.";
    }

    private boolean isMember(ParticipantGroup group, Long accountId) {
        return group != null && group.participants() != null && accountId != null
                && group.participants().stream()
                        .anyMatch(participant -> Objects.equals(participant.accountId(), accountId));
    }
}