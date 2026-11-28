package br.com.duotune.service;

import br.com.duotune.dto.PartyGuestDtos.JoinRequest;
import br.com.duotune.dto.PartyGuestDtos.SessionInfo;
import br.com.duotune.dto.PartyGuestDtos.SessionResponse;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.framework.model.GroupParticipant;
import br.com.duotune.framework.model.ParticipantRole;
import br.com.duotune.model.PartyRoom;
import br.com.duotune.repository.PartyRoomRepository;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.Locale;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "framework.instance", havingValue = "partytune")
public class PartyGuestSessionService {
    private final PartyRoomRepository parties;
    private final ConcurrentMap<String, GuestSession> sessions = new ConcurrentHashMap<>();

    public PartyGuestSessionService(PartyRoomRepository parties) {
        this.parties = parties;
    }

    public SessionResponse join(JoinRequest request) {
        String partyCode = request.partyCode().trim().toUpperCase(Locale.ROOT);
        String displayName = request.displayName().trim();
        if (displayName.length() < 2) {
            throw new BusinessException("INVALID_DATA", "O nome deve ter entre 2 e 100 caracteres.");
        }

        PartyRoom party = parties.findByJoinCodeIgnoreCaseAndActiveTrue(partyCode)
                .orElseThrow(() -> new BusinessException("PARTY_NOT_FOUND",
                        "Não encontramos uma festa ativa com esse código."));

        UUID guestId = UUID.randomUUID();
        String accessToken = UUID.randomUUID().toString();
        Instant joinedAt = Instant.now();
        GroupParticipant participant = new GroupParticipant(null, displayName, null, ParticipantRole.GUEST);
        GuestSession session = new GuestSession(guestId, party.getId(), party.getJoinCode(), participant, joinedAt);
        sessions.put(accessToken, session);

        return new SessionResponse(accessToken, guestId, participant.name(), party.getId(), party.getJoinCode(), joinedAt);
    }

    public SessionInfo current(String accessToken) {
        GuestSession session = activeSession(accessToken);
        return new SessionInfo(session.id(), session.participant().name(), session.partyId(),
                session.partyCode(), session.joinedAt());
    }

    /** Ends the guest session voluntarily; deleting an unknown token is harmless. */
    public void leave(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) return;
        sessions.remove(accessToken);
    }

    public List<GroupParticipant> participantsForParty(Long partyId) {
        return sessions.values().stream()
                .filter(session -> Objects.equals(session.partyId(), partyId))
                .map(GuestSession::participant)
                .toList();
    }

    /** Remove as sessões da sala quando o DJ a encerra. */
    public int revokeForParty(Long partyId) {
        int removed = 0;
        for (var entry : sessions.entrySet()) {
            if (Objects.equals(entry.getValue().partyId(), partyId)
                    && sessions.remove(entry.getKey(), entry.getValue())) {
                removed++;
            }
        }
        return removed;
    }

    private GuestSession activeSession(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw invalidSession();
        }

        GuestSession session = sessions.get(accessToken);
        if (session == null) {
            throw invalidSession();
        }

        PartyRoom party = parties.findById(session.partyId()).orElse(null);
        if (party == null || !party.isActive()) {
            sessions.remove(accessToken, session);
            throw new BusinessException("GUEST_SESSION_EXPIRED",
                    "O DJ encerrou a festa e sua sessão foi finalizada.");
        }
        return session;
    }

    private BusinessException invalidSession() {
        return new BusinessException("GUEST_SESSION_INVALID",
                "A sessão do convidado expirou. Entre novamente na festa.");
    }

    private record GuestSession(UUID id, Long partyId, String partyCode,
                                GroupParticipant participant, Instant joinedAt) {}
}
