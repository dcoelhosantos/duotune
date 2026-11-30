package br.com.duotune.instance.partytune;

import br.com.duotune.framework.model.GroupParticipant;
import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.framework.model.ParticipantRole;
import br.com.duotune.framework.policy.ParticipantLinkPolicy;
import br.com.duotune.model.PartyRoom;
import br.com.duotune.repository.PartyRoomRepository;
import br.com.duotune.service.PartyGuestSessionService;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

/** Encontra a festa ativa do DJ e a representa no modelo comum do framework. */
public class PartyTuneParticipantLinkPolicy implements ParticipantLinkPolicy {
    private final PartyRoomRepository parties;
    private final PartyGuestSessionService guestSessions;

    public PartyTuneParticipantLinkPolicy(PartyRoomRepository parties, PartyGuestSessionService guestSessions) {
        this.parties = parties;
        this.guestSessions = guestSessions;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ParticipantGroup> findActiveGroupFor(Long accountId) {
        return parties.findByDj_IdAndActiveTrue(accountId).map(this::toGroup);
    }

    @Override
    public String noActiveGroupMessage() {
        return "Inicie uma festa para acessar a sala musical.";
    }

    @Override
    public String groupChangedMessage() {
        return "Sua festa mudou. Entre novamente na sala.";
    }

    private ParticipantGroup toGroup(PartyRoom party) {
        var dj = party.getDj();
        GroupParticipant host = new GroupParticipant(
                dj.getId(), dj.getName(), dj.getProfileImageUrl(), ParticipantRole.HOST);
        List<GroupParticipant> participants = new ArrayList<>();
        participants.add(host);
        participants.addAll(guestSessions.participantsForParty(party.getId()));
        return new ParticipantGroup(party.getId(), participants);
    }
}
