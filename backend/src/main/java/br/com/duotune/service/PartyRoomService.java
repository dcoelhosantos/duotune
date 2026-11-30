package br.com.duotune.service;

import br.com.duotune.dto.PartyRoomDtos.RoomInfo;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.model.PartyRoom;
import br.com.duotune.model.User;
import br.com.duotune.repository.PartyRoomRepository;
import br.com.duotune.repository.UserRepository;
import java.security.SecureRandom;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "framework.instance", havingValue = "partytune")
public class PartyRoomService {
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PartyRoomRepository parties;
    private final PartyGuestSessionService guestSessions;
    private final RoomService rooms;

    public PartyRoomService(UserRepository users, PartyRoomRepository parties,
            PartyGuestSessionService guestSessions, RoomService rooms) {
        this.users = users;
        this.parties = parties;
        this.guestSessions = guestSessions;
        this.rooms = rooms;
    }

    @Transactional
    public RoomInfo create(String email) {
        User dj = user(email);
        users.lockParticipants(List.of(dj.getId()));
        if (parties.existsByDj_IdAndActiveTrue(dj.getId())) {
            throw new BusinessException("PARTY_ALREADY_ACTIVE", "Você já tem uma festa ativa.");
        }

        PartyRoom party = new PartyRoom();
        party.setDj(dj);
        party.setJoinCode(generateUniqueCode());
        return info(parties.save(party));
    }

    @Transactional(readOnly = true)
    public RoomInfo current(String email) {
        User dj = user(email);
        PartyRoom party = parties.findByDj_IdAndActiveTrue(dj.getId())
                .orElseThrow(() -> new BusinessException("PARTY_NOT_FOUND", "Você não possui uma festa ativa."));
        return info(party);
    }

    @Transactional
    public void close(String email) {
        User dj = user(email);
        users.lockParticipants(List.of(dj.getId()));
        PartyRoom party = parties.findByDj_IdAndActiveTrue(dj.getId())
                .orElseThrow(() -> new BusinessException("PARTY_NOT_FOUND", "Você não possui uma festa ativa."));

        rooms.closePartyRoom(party.getId());
        party.close();
        guestSessions.revokeForParty(party.getId());
        parties.save(party);
    }

    private User user(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ApplicationException(ErrorType.UNAUTHENTICATED,
                        "Usuário não encontrado. Entre novamente."));
    }

    private String generateUniqueCode() {
        String code;
        do {
            StringBuilder value = new StringBuilder("PTY-");
            for (int index = 0; index < 5; index++) {
                value.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            code = value.toString();
        } while (parties.existsByJoinCode(code));
        return code;
    }

    private RoomInfo info(PartyRoom party) {
        return new RoomInfo(party.getId(), party.getJoinCode(), party.isActive(),
                party.getStartedAt(), party.getClosedAt());
    }
}
