package br.com.duotune.instance.multitune;

import br.com.duotune.config.StompAccessInterceptor;
import br.com.duotune.dto.RoomDtos.Member;
import br.com.duotune.dto.RoomDtos.RoomInfo;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.integration.room.RoomPublisher;
import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.User;
import br.com.duotune.port.music.TrackCatalog;
import br.com.duotune.port.room.RoomStatePersistence;
import br.com.duotune.repository.MultiTuneGroupRepository;
import br.com.duotune.repository.UserRepository;
import br.com.duotune.service.MultiTuneGroupParticipantsChangedEvent;
import br.com.duotune.service.RoomPlaylistService;
import br.com.duotune.service.RoomService;
import br.com.duotune.service.RoomStore;
import br.com.duotune.service.TokenService;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MultiTuneRoomAccessTest {
    private static final Instant NOW = Instant.parse("2026-12-12T05:00:00Z");

    private UserRepository users;
    private MultiTuneGroupRepository groups;
    private TokenService tokens;
    private RoomPublisher publisher;
    private MultiTuneParticipantLinkPolicy linkPolicy;
    private StompAccessInterceptor stompAccess;
    private RoomService roomService;

    private User ana;
    private User bia;
    private User caio;
    private User davi;
    private User outsider;
    private User formingUser;
    private User otherGroupUser;
    private MultiTuneGroup activeGroup;
    private MultiTuneGroup otherGroup;
    private Map<String, String> userTokens;

    @BeforeEach
    void setUp() {
        userTokens = new HashMap<>();
        users = mock(UserRepository.class);
        groups = mock(MultiTuneGroupRepository.class);
        tokens = mock(TokenService.class);
        publisher = mock(RoomPublisher.class);
        TrackCatalog catalog = mock(TrackCatalog.class);
        RoomPlaylistService playlists = mock(RoomPlaylistService.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<RoomStatePersistence> persistence = mock(ObjectProvider.class);
        when(persistence.getIfAvailable()).thenReturn(null);

        linkPolicy = new MultiTuneParticipantLinkPolicy(groups);
        stompAccess = new StompAccessInterceptor(tokens, users, linkPolicy);
        roomService = new RoomService(
                users, linkPolicy, new MultiTuneMusicRoomPolicy(), publisher, stompAccess,
                catalog, playlists, new RoomStore(persistence));

        ana = user(1L, "ana@mail.com", "Ana");
        bia = user(2L, "bia@mail.com", "Bia");
        caio = user(3L, "caio@mail.com", "Caio");
        davi = user(4L, "davi@mail.com", "Davi");
        outsider = user(5L, "outsider@mail.com", "Estranho");
        formingUser = user(6L, "forming@mail.com", "EmFormacao");
        otherGroupUser = user(7L, "other@mail.com", "OutroGrupo");

        activeGroup = group(50L, ana, bia, caio, davi);
        otherGroup = group(60L, otherGroupUser, user(8L, "m8@mail.com", "M8"), user(9L, "m9@mail.com", "M9"));

        for (User u : List.of(ana, bia, caio, davi, outsider, formingUser, otherGroupUser)) {
            when(users.findByEmail(u.getEmail())).thenReturn(Optional.of(u));
            String token = createToken(u.getEmail());
            userTokens.put(u.getEmail(), token);
            when(tokens.validateToken(token)).thenReturn(u.getEmail());
        }

        for (User member : List.of(ana, bia, caio, davi)) {
            when(groups.findActiveByMemberUserId(member.getId())).thenReturn(Optional.of(activeGroup));
        }
        when(groups.findActiveByMemberUserId(outsider.getId())).thenReturn(Optional.empty());
        when(groups.findActiveByMemberUserId(formingUser.getId())).thenReturn(Optional.empty());
        when(groups.findActiveByMemberUserId(otherGroupUser.getId())).thenReturn(Optional.of(otherGroup));
        when(publisher.isRoomDestination(50L, "/topic/duos/50/room")).thenReturn(true);
    }

    @Test
    void activeGroupMembersShareTheSameRoomAndCanSubscribeToGroupTopic() {
        RoomInfo anaRoom = roomService.current(ana.getEmail());
        RoomInfo biaRoom = roomService.current(bia.getEmail());
        RoomInfo caioRoom = roomService.current(caio.getEmail());

        assertEquals(50L, anaRoom.duoId());
        assertEquals(50L, biaRoom.duoId());
        assertEquals(50L, caioRoom.duoId());
        assertEquals(List.of(1L, 2L, 3L, 4L), anaRoom.members().stream().map(Member::id).toList());

        connect("sess-ana", ana.getEmail(), "client-ana");
        connect("sess-bia", bia.getEmail(), "client-bia");
        assertNotNull(subscribe("sess-ana", "/topic/duos/50/room"));
        assertNotNull(subscribe("sess-bia", "/topic/duos/50/room"));
        assertNotNull(outbound("sess-ana", "/topic/duos/50/room"));
        assertNotNull(outbound("sess-bia", "/topic/duos/50/room"));
    }

    @Test
    void rejectsUsersWithoutActiveGroupInRestAndStomp() {
        ApplicationException noGroupError = assertThrows(ApplicationException.class,
                () -> roomService.current(outsider.getEmail()));
        assertEquals(ErrorType.CONFLICT, noGroupError.getType());
        assertEquals(linkPolicy.noActiveGroupMessage(), noGroupError.getMessage());

        ApplicationException formingError = assertThrows(ApplicationException.class,
                () -> roomService.current(formingUser.getEmail()));
        assertEquals(ErrorType.CONFLICT, formingError.getType());

        connect("sess-outsider", outsider.getEmail(), "client-out");
        assertThrows(AccessDeniedException.class,
                () -> subscribe("sess-outsider", "/topic/duos/50/room"));
        assertNull(outbound("sess-outsider", "/topic/duos/50/room"));
    }

    @Test
    void rejectsMemberFromDifferentGroupAttemptingToAccessAnotherGroupsTopic() {
        connect("sess-other", otherGroupUser.getEmail(), "client-other");

        assertNotNull(subscribe("sess-other", "/topic/duos/60/room"));
        assertThrows(AccessDeniedException.class,
                () -> subscribe("sess-other", "/topic/duos/50/room"));
        assertNull(outbound("sess-other", "/topic/duos/50/room"));
    }

    @Test
    void leavingGroupRevokesStompAccessAndRemovesUserFromActiveRoom() {
        connect("sess-ana", ana.getEmail(), "client-ana");
        connect("sess-davi", davi.getEmail(), "client-davi");
        subscribe("sess-ana", "/topic/duos/50/room");
        subscribe("sess-davi", "/topic/duos/50/room");
        roomService.subscribe(ana.getEmail(), "/topic/duos/50/room", "sess-ana", "sub-1");
        roomService.subscribe(davi.getEmail(), "/topic/duos/50/room", "sess-davi", "sub-2");

        // Davi sai do grupo (4 -> 3 membros: grupo continua ativo)
        activeGroup.removeMember(davi.getId(), NOW.plusSeconds(10));
        when(groups.findActiveByMemberUserId(davi.getId())).thenReturn(Optional.empty());

        var event = new MultiTuneGroupParticipantsChangedEvent(50L, davi.getId(), true);
        stompAccess.onMultiTuneGroupParticipantsChanged(event);
        roomService.onMultiTuneGroupParticipantsChanged(event);

        assertFalse(stompAccess.isSessionActive("sess-davi"));
        assertNull(outbound("sess-davi", "/topic/duos/50/room"));
        assertTrue(stompAccess.isSessionActive("sess-ana"));
        assertNotNull(outbound("sess-ana", "/topic/duos/50/room"));

        RoomInfo updated = roomService.current(ana.getEmail());
        assertEquals(List.of(1L, 2L, 3L), updated.members().stream().map(Member::id).toList());
        assertEquals(List.of(1L), updated.state().onlineUserIds());
        assertThrows(ApplicationException.class, () -> roomService.current(davi.getEmail()));
    }

    @Test
    void droppingBelowMinimumParticipantsRevokesAllGroupSessions() {
        connect("sess-ana", ana.getEmail(), "client-ana");
        connect("sess-bia", bia.getEmail(), "client-bia");
        subscribe("sess-ana", "/topic/duos/50/room");
        subscribe("sess-bia", "/topic/duos/50/room");
        roomService.subscribe(ana.getEmail(), "/topic/duos/50/room", "sess-ana", "sub-1");

        var deactivated = new MultiTuneGroupParticipantsChangedEvent(50L, caio.getId(), false);
        stompAccess.onMultiTuneGroupParticipantsChanged(deactivated);
        roomService.onMultiTuneGroupParticipantsChanged(deactivated);

        assertFalse(stompAccess.isSessionActive("sess-ana"));
        assertFalse(stompAccess.isSessionActive("sess-bia"));
        assertNull(outbound("sess-ana", "/topic/duos/50/room"));
        assertNull(outbound("sess-bia", "/topic/duos/50/room"));
    }

    private Message<?> connect(String sessionId, String email, String clientId) {
        StompHeaderAccessor headers = StompHeaderAccessor.create(StompCommand.CONNECT);
        headers.setSessionId(sessionId);
        headers.setNativeHeader("Authorization", "Bearer " + tokenFor(email));
        headers.setNativeHeader("room-client-id", clientId);
        headers.setLeaveMutable(true);
        return stompAccess.preSend(MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders()), mock(MessageChannel.class));
    }

    private Message<?> subscribe(String sessionId, String destination) {
        StompHeaderAccessor headers = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        headers.setSessionId(sessionId);
        headers.setDestination(destination);
        headers.setLeaveMutable(true);
        return stompAccess.preSend(MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders()), mock(MessageChannel.class));
    }

    private Message<?> outbound(String sessionId, String destination) {
        SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        headers.setSessionId(sessionId);
        headers.setDestination(destination);
        return stompAccess.outbound().preSend(
                MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders()),
                mock(MessageChannel.class));
    }

    private String tokenFor(String email) {
        return userTokens.computeIfAbsent(email, MultiTuneRoomAccessTest::createToken);
    }

    private static String createToken(String email) {
        return JWT.create()
                .withSubject(email)
                .withExpiresAt(Instant.now().plusSeconds(3600))
                .sign(Algorithm.HMAC256("test-secret-for-unit-test"));
    }

    private static User user(Long id, String email, String name) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setName(name);
        return user;
    }

    private static MultiTuneGroup group(Long id, User... members) {
        MultiTuneGroup group = new MultiTuneGroup();
        group.setId(id);
        for (int i = 0; i < members.length; i++) {
            group.addMember(members[i], NOW.plusSeconds(i));
        }
        return group;
    }
}
