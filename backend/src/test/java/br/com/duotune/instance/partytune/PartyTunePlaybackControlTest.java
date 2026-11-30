package br.com.duotune.instance.partytune;

import br.com.duotune.config.StompAccessInterceptor;
import br.com.duotune.controller.RoomController;
import br.com.duotune.controller.SpotifyOAuthController;
import br.com.duotune.dto.RoomDtos.AddPlaylistRequest;
import br.com.duotune.dto.RoomDtos.AddTrackRequest;
import br.com.duotune.dto.RoomDtos.PlaybackRequest;
import br.com.duotune.dto.RoomDtos.ReadyRequest;
import br.com.duotune.dto.RoomDtos.State;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.framework.model.GroupParticipant;
import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.framework.model.ParticipantRole;
import br.com.duotune.framework.policy.ParticipantLinkPolicy;
import br.com.duotune.integration.room.RoomPublisher;
import br.com.duotune.integration.spotify.SpotifyFacade;
import br.com.duotune.model.User;
import br.com.duotune.port.music.TrackCatalog;
import br.com.duotune.port.room.RoomSessionAccess;
import br.com.duotune.port.room.RoomStatePersistence;
import br.com.duotune.repository.UserRepository;
import br.com.duotune.service.RoomPlaylistService;
import br.com.duotune.service.RoomService;
import br.com.duotune.service.RoomStore;
import br.com.duotune.service.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PartyTunePlaybackControlTest {
    private static final String DJ_EMAIL = "dj@partytune.com";
    private static final String NON_DJ_EMAIL = "convidado@partytune.com";
    private static final String CLIENT_ID = "11111111-1111-1111-1111-111111111111";
    private static final String OTHER_CLIENT_ID = "22222222-2222-2222-2222-222222222222";
    private static final String TRACK_1 = "4cOdK2wGLETKBW3PvgPWqT";
    private static final String TRACK_2 = "7GhIk7Il098yCjg4BQjzvb";

    private UserRepository users;
    private ParticipantLinkPolicy participantLinks;
    private PartyTuneMusicRoomPolicy roomPolicy;
    private RoomPublisher publisher;
    private RoomSessionAccess access;
    private TrackCatalog catalog;
    private RoomPlaylistService playlists;
    private RoomStore store;
    private RoomService roomService;
    private User dj;
    private ParticipantGroup partyGroup;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        participantLinks = mock(ParticipantLinkPolicy.class);
        roomPolicy = new PartyTuneMusicRoomPolicy();
        publisher = mock(RoomPublisher.class);
        access = mock(RoomSessionAccess.class);
        catalog = mock(TrackCatalog.class);
        playlists = mock(RoomPlaylistService.class);

        ObjectProvider<RoomStatePersistence> persistenceProvider = mock(ObjectProvider.class);
        when(persistenceProvider.getIfAvailable()).thenReturn(null);
        store = new RoomStore(persistenceProvider);

        roomService = new RoomService(users, participantLinks, roomPolicy, publisher, access, catalog, playlists, store);

        dj = user(1L, DJ_EMAIL, "DJ Ana");
        partyGroup = new ParticipantGroup(42L, List.of(
                new GroupParticipant(1L, "DJ Ana", null, ParticipantRole.HOST),
                new GroupParticipant(null, "Convidado 1", null, ParticipantRole.GUEST),
                new GroupParticipant(null, "Convidado 2", null, ParticipantRole.GUEST)));

        when(users.findByEmail(DJ_EMAIL)).thenReturn(Optional.of(dj));
        when(participantLinks.findActiveGroupFor(1L)).thenReturn(Optional.of(partyGroup));
        when(publisher.isRoomDestination(42L, "/topic/duos/42/room")).thenReturn(true);
        when(access.isSessionActive("dj-session")).thenReturn(true);
        when(access.isClientActive(1L, CLIENT_ID)).thenReturn(true);
    }

    @Test
    void djCanEnableReadinessAndControlPlaybackWithoutGuestsHavingSpotify() {
        TrackCatalog.Track first = new TrackCatalog.Track(TRACK_1, "Track 1", "Artist 1", null, 180000L);
        TrackCatalog.Track second = new TrackCatalog.Track(TRACK_2, "Track 2", "Artist 2", null, 200000L);
        when(catalog.track(DJ_EMAIL, TRACK_1)).thenReturn(first);
        when(catalog.track(DJ_EMAIL, TRACK_2)).thenReturn(second);

        roomService.subscribe(DJ_EMAIL, "/topic/duos/42/room", "dj-session", "sub-1");
        roomService.addTrack(DJ_EMAIL, new AddTrackRequest(TRACK_1));
        State queued = roomService.addTrack(DJ_EMAIL, new AddTrackRequest(TRACK_2));
        State readyState = roomService.readiness(DJ_EMAIL, new ReadyRequest(CLIENT_ID, true));

        assertEquals(1, readyState.readyUsers().size());
        assertEquals(1L, readyState.readyUsers().get(0).userId());
        verify(catalog, times(1)).requirePremium(DJ_EMAIL);

        State playing = roomService.playback(DJ_EMAIL, new PlaybackRequest("PLAY", null, queued.playback().revision()));
        assertTrue(playing.playback().playing());
        assertEquals(2, playing.queue().size());

        State seeked = roomService.playback(DJ_EMAIL, new PlaybackRequest("SEEK", 30000L, playing.playback().revision()));
        assertEquals(30000L, seeked.playback().positionMs());
        assertTrue(seeked.playback().playing());

        State next = roomService.playback(DJ_EMAIL, new PlaybackRequest("NEXT", null, seeked.playback().revision()));
        assertEquals(1, next.queue().size());
        assertEquals(TRACK_2, next.queue().get(0).track().id());
        assertTrue(next.playback().playing());

        State paused = roomService.playback(DJ_EMAIL, new PlaybackRequest("PAUSE", null, next.playback().revision()));
        assertFalse(paused.playback().playing());
    }

    @Test
    void playbackRequiresDjSpotifyPremiumAndPausesWhenDjIsNoLongerReady() {
        TrackCatalog.Track first = new TrackCatalog.Track(TRACK_1, "Track 1", "Artist 1", null, 180000L);
        when(catalog.track(DJ_EMAIL, TRACK_1)).thenReturn(first);

        roomService.subscribe(DJ_EMAIL, "/topic/duos/42/room", "dj-session", "sub-1");
        State queued = roomService.addTrack(DJ_EMAIL, new AddTrackRequest(TRACK_1));

        ApplicationException notReady = assertThrows(ApplicationException.class,
                () -> roomService.playback(DJ_EMAIL, new PlaybackRequest("PLAY", null, queued.playback().revision())));
        assertEquals(ErrorType.CONFLICT, notReady.getType());
        assertEquals(roomPolicy.playbackUnavailableMessage(), notReady.getMessage());

        doThrow(new ApplicationException(ErrorType.CONFLICT, "É necessário Spotify Premium para habilitar a reprodução na sala."))
                .when(catalog).requirePremium(DJ_EMAIL);
        ApplicationException nonPremium = assertThrows(ApplicationException.class,
                () -> roomService.readiness(DJ_EMAIL, new ReadyRequest(CLIENT_ID, true)));
        assertEquals(ErrorType.CONFLICT, nonPremium.getType());

        doNothing().when(catalog).requirePremium(DJ_EMAIL);
        roomService.readiness(DJ_EMAIL, new ReadyRequest(CLIENT_ID, true));
        State playing = roomService.playback(DJ_EMAIL, new PlaybackRequest("PLAY", null, queued.playback().revision()));
        assertTrue(playing.playback().playing());

        State afterUnreadiness = roomService.readiness(DJ_EMAIL, new ReadyRequest(CLIENT_ID, false));
        assertFalse(afterUnreadiness.playback().playing());
    }

    @Test
    void nonDjCannotEnableReadinessAlterQueueOrExecutePlaybackCommands() {
        User nonDj = user(2L, NON_DJ_EMAIL, "Convidado Com Conta");
        when(users.findByEmail(NON_DJ_EMAIL)).thenReturn(Optional.of(nonDj));
        when(participantLinks.findActiveGroupFor(2L)).thenReturn(Optional.of(partyGroup));
        when(access.isSessionActive("other-session")).thenReturn(true);
        when(access.isClientActive(2L, OTHER_CLIENT_ID)).thenReturn(true);

        TrackCatalog.Track first = new TrackCatalog.Track(TRACK_1, "Track 1", "Artist 1", null, 180000L);
        when(catalog.track(DJ_EMAIL, TRACK_1)).thenReturn(first);

        roomService.subscribe(DJ_EMAIL, "/topic/duos/42/room", "dj-session", "sub-dj");
        State queued = roomService.addTrack(DJ_EMAIL, new AddTrackRequest(TRACK_1));
        roomService.readiness(DJ_EMAIL, new ReadyRequest(CLIENT_ID, true));
        roomService.subscribe(NON_DJ_EMAIL, "/topic/duos/42/room", "other-session", "sub-other");

        clearInvocations(catalog);

        ApplicationException readinessDenied = assertThrows(ApplicationException.class,
                () -> roomService.readiness(NON_DJ_EMAIL, new ReadyRequest(OTHER_CLIENT_ID, true)));
        assertEquals(ErrorType.FORBIDDEN, readinessDenied.getType());
        assertEquals(roomPolicy.playbackPermissionDeniedMessage(), readinessDenied.getMessage());

        ApplicationException addDenied = assertThrows(ApplicationException.class,
                () -> roomService.addTrack(NON_DJ_EMAIL, new AddTrackRequest(TRACK_2)));
        assertEquals(ErrorType.FORBIDDEN, addDenied.getType());
        assertEquals(roomPolicy.queuePermissionDeniedMessage(), addDenied.getMessage());

        ApplicationException removeDenied = assertThrows(ApplicationException.class,
                () -> roomService.removeTrack(NON_DJ_EMAIL, queued.queue().get(0).id()));
        assertEquals(ErrorType.FORBIDDEN, removeDenied.getType());

        ApplicationException playbackDenied = assertThrows(ApplicationException.class,
                () -> roomService.playback(NON_DJ_EMAIL, new PlaybackRequest("PLAY", null, queued.playback().revision())));
        assertEquals(ErrorType.FORBIDDEN, playbackDenied.getType());
        assertEquals(roomPolicy.playbackPermissionDeniedMessage(), playbackDenied.getMessage());

        verifyNoInteractions(catalog);
    }

    @Test
    void policyRestrictsQueueEnableAndPlaybackControlOnlyToHost() {
        assertTrue(roomPolicy.canManageQueue(partyGroup, 1L));
        assertTrue(roomPolicy.canEnablePlayback(partyGroup, 1L));
        assertTrue(roomPolicy.canControlPlayback(partyGroup, 1L));
        assertTrue(roomPolicy.canStartPlayback(partyGroup, Set.of(1L)));

        assertFalse(roomPolicy.canManageQueue(partyGroup, null));
        assertFalse(roomPolicy.canEnablePlayback(partyGroup, null));
        assertFalse(roomPolicy.canControlPlayback(partyGroup, null));
        assertFalse(roomPolicy.canManageQueue(partyGroup, 2L));
        assertFalse(roomPolicy.canEnablePlayback(partyGroup, 2L));
        assertFalse(roomPolicy.canControlPlayback(partyGroup, 2L));
        assertFalse(roomPolicy.canStartPlayback(partyGroup, Set.of(2L)));
        assertFalse(roomPolicy.canStartPlayback(partyGroup, Set.of()));
    }

    @Test
    void guestsWithoutAccountCannotConnectSpotifyUseRoomControlsOrOpenStompSession() {
        SpotifyOAuthController spotifyController = new SpotifyOAuthController(mock(SpotifyFacade.class), "http://127.0.0.1:5173");
        HttpServletRequest httpRequest = mock(HttpServletRequest.class);
        assertThrows(InsufficientAuthenticationException.class, () -> spotifyController.authorize(null, httpRequest));
        assertThrows(InsufficientAuthenticationException.class, () -> spotifyController.status(null));
        assertThrows(InsufficientAuthenticationException.class, () -> spotifyController.token(null));
        assertThrows(InsufficientAuthenticationException.class, () -> spotifyController.refresh(null));
        assertThrows(InsufficientAuthenticationException.class, () -> spotifyController.disconnect(null, httpRequest));

        RoomController roomController = new RoomController(roomService);
        assertThrows(InsufficientAuthenticationException.class,
                () -> roomController.addTrack(null, new AddTrackRequest(TRACK_1)));
        assertThrows(InsufficientAuthenticationException.class,
                () -> roomController.addPlaylist(null, 1L, new AddPlaylistRequest(List.of(TRACK_1))));
        assertThrows(InsufficientAuthenticationException.class,
                () -> roomController.removeTrack(null, UUID.randomUUID().toString()));
        assertThrows(InsufficientAuthenticationException.class,
                () -> roomController.playback(null, new PlaybackRequest("PLAY", null, 0)));
        assertThrows(InsufficientAuthenticationException.class,
                () -> roomController.readiness(null, new ReadyRequest(CLIENT_ID, true)));

        StompAccessInterceptor interceptor = new StompAccessInterceptor(
                mock(TokenService.class), users, participantLinks);
        StompHeaderAccessor headers = StompHeaderAccessor.create(StompCommand.CONNECT);
        headers.setSessionId("guest-stomp");
        headers.setNativeHeader("X-Guest-Session", "guest-token");
        headers.setLeaveMutable(true);
        var message = MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());

        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message, mock(MessageChannel.class)));
    }

    private static User user(Long id, String email, String name) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setName(name);
        return user;
    }
}