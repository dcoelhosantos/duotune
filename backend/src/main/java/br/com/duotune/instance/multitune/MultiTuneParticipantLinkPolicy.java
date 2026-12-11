package br.com.duotune.instance.multitune;

import br.com.duotune.framework.model.GroupParticipant;
import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.framework.model.ParticipantRole;
import br.com.duotune.framework.policy.ParticipantLinkPolicy;
import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.MultiTuneGroupMember;
import br.com.duotune.model.User;
import br.com.duotune.repository.MultiTuneGroupRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

/** Resolve o grupo MultiTune ativo (3 a 10 amigos) ao qual uma conta pertence. */
public class MultiTuneParticipantLinkPolicy implements ParticipantLinkPolicy {
    private final MultiTuneGroupRepository groups;

    public MultiTuneParticipantLinkPolicy(MultiTuneGroupRepository groups) {
        this.groups = groups;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ParticipantGroup> findActiveGroupFor(Long accountId) {
        if (accountId == null) return Optional.empty();
        return groups.findActiveByMemberUserId(accountId).map(this::toGroup);
    }

    @Override
    public String noActiveGroupMessage() {
        return "Forme ou entre em um grupo ativo (3 a 10 amigos) para acessar a sala musical.";
    }

    @Override
    public String groupChangedMessage() {
        return "Seu grupo mudou. Entre novamente na sala.";
    }

    private ParticipantGroup toGroup(MultiTuneGroup group) {
        List<GroupParticipant> participants = group.getMembers().stream()
                .map(MultiTuneGroupMember::getUser)
                .map(this::participant)
                .toList();
        return new ParticipantGroup(group.getId(), participants);
    }

    private GroupParticipant participant(User user) {
        return new GroupParticipant(
                user.getId(), user.getName(), user.getProfileImageUrl(), ParticipantRole.MEMBER);
    }
}