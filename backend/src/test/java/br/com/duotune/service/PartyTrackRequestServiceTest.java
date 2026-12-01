package br.com.duotune.service;

import br.com.duotune.controller.PartyTrackRequestController;
import br.com.duotune.dto.PartyGuestDtos.SessionInfo;
import br.com.duotune.dto.PartyTrackRequestDtos.CreateTrackRequest;
import br.com.duotune.dto.PartyTrackRequestDtos.GuestRoomView;
import br.com.duotune.dto.PartyTrackRequestDtos.TrackRequestInfo;
import br.com.duotune.dto.RoomDtos.Playback;
import br.com.duotune.dto.RoomDtos.QueueEntry;
import br.com.duotune.dto.RoomDtos.State;
import br.com.duotune.dto.TrackResponseDTO;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.framework.model.GroupParticipant;
import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.framework.model.ParticipantRole;
import br.com.duotune.framework.policy.ParticipantLinkPolicy;
import br.com.duotune.instance.partytune.PartyTuneMusicRoomPolicy;
import br.com.duotune.model.PartyRoom;
import br.com.duotune.model.PartyTrackRequest;
import br.com.duotune.model.User;
import br.com.duotune.model.enums.PartyTrackRequestStatus;
import br.com.duotune.port.music.TrackCatalog;
import br.com.duotune.port.music.TrackSearch;
import br.com.duotune.repository.PartyRoomRepository;
import br.com.duotune.repository.PartyTrackRequestRepository;
import br.com.duotune.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PartyTrackRequestServiceTest {
    private static final String VALID_TRACK_ID = "4cOdK2wGLETKBW3PvgPWqT";

    private PartyTrackRequestRepository requests;
    private PartyRoomRepository parties;
    private UserRepository users;
    private PartyGuestSessionService guestSessions;
    private TrackSearch trackSearch;
    private TrackCatalog trackCatalog;
    private RoomService roomService;
    private ParticipantLinkPolicy participantLinks;
    private PartyTrackRequestService service;

    @BeforeEach
    void setUp() {
        requests = mock(PartyTrackRequestRepository.class);
        parties = mock(PartyRoomRepository.class);
        users = mock(UserRepository.class);
        guestSessions = mock(PartyGuestSessionService.class);
        trackSearch = mock(TrackSearch.class);
        trackCatalog = mock(TrackCatalog.class);
        roomService = mock(RoomService.class);
        participantLinks = mock(ParticipantLinkPolicy.class);

        service = new PartyTrackRequestService(
                requests, parties, users, guestSessions, trackSearch,
                trackCatalog, roomService, participantLinks);
    }

    @Test
    void guestSubmitsPendingRequestWithCanonicalServerMetadataWithoutAddingToQueue() {
        User dj = user(1L, "dj@party.com", "DJ Ana");
        PartyRoom party = activeParty(10L, dj, "PTY-12345");
        UUID guestId = UUID.randomUUID();
        SessionInfo guestSession = new SessionInfo(guestId, "Carlos", 10L, "PTY-12345", Instant.now());
        TrackCatalog.Track canonical = new TrackCatalog.Track(
                VALID_TRACK_ID, "Never Gonna Give You Up", "Rick Astley", "https://img/canonical.jpg", 213000L);

        when(guestSessions.current("guest-token")).thenReturn(guestSession);
        when(parties.findById(10L)).thenReturn(Optional.of(party));
        when(requests.existsByPartyRoom_IdAndTrackIdAndStatus(10L, VALID_TRACK_ID, PartyTrackRequestStatus.PENDING))
                .thenReturn(false);
        when(trackCatalog.track("dj@party.com", VALID_TRACK_ID)).thenReturn(canonical);
        when(requests.save(any(PartyTrackRequest.class))).thenAnswer(invocation -> {
            PartyTrackRequest saved = invocation.getArgument(0);
            saved.setId(55L);
            return saved;
        });

        TrackRequestInfo result = service.submit("guest-token", new CreateTrackRequest(VALID_TRACK_ID));

        assertEquals(55L, result.id());
        assertEquals(10L, result.partyId());
        assertEquals(guestId, result.guestId());
        assertEquals("Carlos", result.guestName());
        assertEquals(VALID_TRACK_ID, result.trackId());
        assertEquals("Never Gonna Give You Up", result.title());
        assertEquals("Rick Astley", result.artist());
        assertEquals("https://img/canonical.jpg", result.imageUrl());
        assertEquals(213000L, result.durationMs());
        assertEquals(PartyTrackRequestStatus.PENDING, result.status());
        assertNull(result.moderatedAt());
        verify(trackCatalog).track("dj@party.com", VALID_TRACK_ID);
        verifyNoInteractions(roomService);
    }

    @Test
    void guestCannotSubmitDuplicatePendingTrackInSameParty() {
        User dj = user(1L, "dj@party.com", "DJ Ana");
        PartyRoom party = activeParty(10L, dj, "PTY-12345");
        SessionInfo guestSession = new SessionInfo(UUID.randomUUID(), "Carlos", 10L, "PTY-12345", Instant.now());

        when(guestSessions.current("guest-token")).thenReturn(guestSession);
        when(parties.findById(10L)).thenReturn(Optional.of(party));
        when(requests.existsByPartyRoom_IdAndTrackIdAndStatus(10L, VALID_TRACK_ID, PartyTrackRequestStatus.PENDING))
                .thenReturn(true);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.submit("guest-token", new CreateTrackRequest(VALID_TRACK_ID)));

        assertEquals("TRACK_REQUEST_ALREADY_PENDING", error.getCode());
        verify(requests, never()).save(any());
        verifyNoInteractions(trackCatalog, roomService);
    }

    @Test
    void invalidGuestSessionCannotSubmitTrackRequest() {
        when(guestSessions.current("bad-token"))
                .thenThrow(new BusinessException("GUEST_SESSION_INVALID", "Sessão inválida."));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.submit("bad-token", new CreateTrackRequest(VALID_TRACK_ID)));

        assertEquals("GUEST_SESSION_INVALID", error.getCode());
        verifyNoInteractions(requests, trackCatalog, roomService);
    }

    @Test
    void djAcceptsPendingRequestAtomicallyBeforeInsertingTrackIntoQueue() {
        User dj = user(1L, "dj@party.com", "DJ Ana");
        PartyRoom party = activeParty(10L, dj, "PTY-12345");
        PartyTrackRequest pending = new PartyTrackRequest(
                party, UUID.randomUUID(), "Carlos", VALID_TRACK_ID,
                "Evidências", "Chitãozinho & Xororó", "https://img/ev.jpg", 296000L);
        pending.setId(77L);

        TrackCatalog.Track expectedTrack = new TrackCatalog.Track(
                VALID_TRACK_ID, "Evidências", "Chitãozinho & Xororó", "https://img/ev.jpg", 296000L);

        when(users.findByEmail("dj@party.com")).thenReturn(Optional.of(dj));
        when(requests.findByIdForUpdate(77L)).thenReturn(Optional.of(pending));
        when(requests.transitionStatus(
                eq(77L), eq(PartyTrackRequestStatus.PENDING), eq(PartyTrackRequestStatus.ACCEPTED), any(Instant.class)))
                .thenReturn(1);

        TrackRequestInfo accepted = service.accept("dj@party.com", 77L);

        assertEquals(PartyTrackRequestStatus.ACCEPTED, accepted.status());
        assertNotNull(accepted.moderatedAt());
        assertEquals(296000L, accepted.durationMs());

        InOrder order = inOrder(requests, roomService);
        order.verify(requests).findByIdForUpdate(77L);
        order.verify(requests).transitionStatus(
                eq(77L), eq(PartyTrackRequestStatus.PENDING), eq(PartyTrackRequestStatus.ACCEPTED), any(Instant.class));
        order.verify(roomService).enqueueApprovedTrack("dj@party.com", 10L, expectedTrack);
    }

    @Test
    void concurrentAcceptThatLosesAtomicTransitionDoesNotEnqueueTrack() {
        User dj = user(1L, "dj@party.com", "DJ Ana");
        PartyRoom party = activeParty(10L, dj, "PTY-12345");
        PartyTrackRequest pending = new PartyTrackRequest(
                party, UUID.randomUUID(), "Carlos", VALID_TRACK_ID,
                "Evidências", "Chitãozinho & Xororó", "https://img/ev.jpg", 296000L);
        pending.setId(78L);

        when(users.findByEmail("dj@party.com")).thenReturn(Optional.of(dj));
        when(requests.findByIdForUpdate(78L)).thenReturn(Optional.of(pending));
        when(requests.transitionStatus(
                eq(78L), eq(PartyTrackRequestStatus.PENDING), eq(PartyTrackRequestStatus.ACCEPTED), any(Instant.class)))
                .thenReturn(0);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.accept("dj@party.com", 78L));

        assertEquals("TRACK_REQUEST_ALREADY_MODERATED", error.getCode());
        verifyNoInteractions(roomService);
    }

    @Test
    void djRejectsPendingRequestAndKeepsTrackOutOfQueue() {
        User dj = user(1L, "dj@party.com", "DJ Ana");
        PartyRoom party = activeParty(10L, dj, "PTY-12345");
        PartyTrackRequest pending = new PartyTrackRequest(
                party, UUID.randomUUID(), "Carlos", VALID_TRACK_ID,
                "Evidências", "Chitãozinho & Xororó", null, 296000L);
        pending.setId(88L);

        when(users.findByEmail("dj@party.com")).thenReturn(Optional.of(dj));
        when(requests.findByIdForUpdate(88L)).thenReturn(Optional.of(pending));
        when(requests.transitionStatus(
                eq(88L), eq(PartyTrackRequestStatus.PENDING), eq(PartyTrackRequestStatus.REJECTED), any(Instant.class)))
                .thenReturn(1);

        TrackRequestInfo rejected = service.reject("dj@party.com", 88L);

        assertEquals(PartyTrackRequestStatus.REJECTED, rejected.status());
        assertNotNull(rejected.moderatedAt());
        verify(requests).transitionStatus(
                eq(88L), eq(PartyTrackRequestStatus.PENDING), eq(PartyTrackRequestStatus.REJECTED), any(Instant.class));
        verifyNoInteractions(roomService, trackCatalog);
    }

    @Test
    void nonDjUserCannotAcceptOrRejectAnotherPartysRequest() {
        User dj = user(1L, "dj@party.com", "DJ Ana");
        User intruder = user(2L, "outro@party.com", "Outro Usuário");
        PartyRoom party = activeParty(10L, dj, "PTY-12345");
        PartyTrackRequest pending = new PartyTrackRequest(
                party, UUID.randomUUID(), "Carlos", VALID_TRACK_ID,
                "Evidências", "Chitãozinho & Xororó", null, 296000L);
        pending.setId(99L);

        when(users.findByEmail("outro@party.com")).thenReturn(Optional.of(intruder));
        when(requests.findByIdForUpdate(99L)).thenReturn(Optional.of(pending));

        BusinessException acceptError = assertThrows(BusinessException.class,
                () -> service.accept("outro@party.com", 99L));
        BusinessException rejectError = assertThrows(BusinessException.class,
                () -> service.reject("outro@party.com", 99L));

        assertEquals("UNAUTHORIZED_ACTION", acceptError.getCode());
        assertEquals("UNAUTHORIZED_ACTION", rejectError.getCode());
        assertEquals(PartyTrackRequestStatus.PENDING, pending.getStatus());
        verify(requests, never()).transitionStatus(any(), any(), any(), any());
        verifyNoInteractions(roomService);
    }

    @Test
    void guestWithoutAccountCannotModerateRequestsOrManageQueueDirectly() {
        PartyTrackRequestController controller = new PartyTrackRequestController(service);

        assertThrows(InsufficientAuthenticationException.class, () -> controller.accept(null, 1L));
        assertThrows(InsufficientAuthenticationException.class, () -> controller.reject(null, 1L));
        assertThrows(InsufficientAuthenticationException.class, () -> controller.listForDj(null, null));

        ParticipantGroup group = new ParticipantGroup(10L, List.of(
                new GroupParticipant(1L, "DJ Ana", null, ParticipantRole.HOST),
                new GroupParticipant(null, "Carlos", null, ParticipantRole.GUEST)));
        PartyTuneMusicRoomPolicy policy = new PartyTuneMusicRoomPolicy();

        assertTrue(policy.canManageQueue(group, 1L));
        assertFalse(policy.canManageQueue(group, null));
        assertFalse(policy.canManageQueue(group, 2L));
    }

    @Test
    void moderatedRequestCannotBeAcceptedOrRejectedAgain() {
        User dj = user(1L, "dj@party.com", "DJ Ana");
        PartyRoom party = activeParty(10L, dj, "PTY-12345");
        PartyTrackRequest alreadyRejected = new PartyTrackRequest(
                party, UUID.randomUUID(), "Carlos", VALID_TRACK_ID,
                "Evidências", "Chitãozinho & Xororó", null, 296000L);
        alreadyRejected.setId(101L);
        alreadyRejected.reject();

        when(users.findByEmail("dj@party.com")).thenReturn(Optional.of(dj));
        when(requests.findByIdForUpdate(101L)).thenReturn(Optional.of(alreadyRejected));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.accept("dj@party.com", 101L));

        assertEquals("TRACK_REQUEST_ALREADY_MODERATED", error.getCode());
        verify(requests, never()).transitionStatus(any(), any(), any(), any());
        verifyNoInteractions(roomService);
    }

    @Test
    void guestCanSearchCatalogAndViewCurrentTrackAndQueue() {
        User dj = user(1L, "dj@party.com", "DJ Ana");
        PartyRoom party = activeParty(10L, dj, "PTY-12345");
        SessionInfo guestSession = new SessionInfo(UUID.randomUUID(), "Carlos", 10L, "PTY-12345", Instant.now());
        ParticipantGroup group = new ParticipantGroup(10L, List.of(
                new GroupParticipant(1L, "DJ Ana", null, ParticipantRole.HOST)));
        TrackCatalog.Track playingTrack = new TrackCatalog.Track(
                VALID_TRACK_ID, "Evidências", "Chitãozinho & Xororó", null, 296000L);
        QueueEntry entry = new QueueEntry("entry-1", playingTrack, 1L);
        State roomState = new State(10L, 3L, List.of(1L), List.of(), List.of(entry),
                new Playback(1L, true, 10000L, 1000L), List.of(), 6000L);

        when(guestSessions.current("guest-token")).thenReturn(guestSession);
        when(trackSearch.searchTracks("evidencias")).thenReturn(List.of(
                new TrackResponseDTO(VALID_TRACK_ID, "Evidências", "Chitãozinho & Xororó", null, null)));
        when(parties.findById(10L)).thenReturn(Optional.of(party));
        when(participantLinks.findActiveGroupFor(1L)).thenReturn(Optional.of(group));
        when(roomService.roomStateForParty(group)).thenReturn(roomState);

        List<TrackResponseDTO> tracks = service.searchTracksForGuest("guest-token", "  evidencias ");
        GuestRoomView view = service.guestRoomView("guest-token");

        assertEquals(1, tracks.size());
        assertEquals(VALID_TRACK_ID, tracks.get(0).id());
        assertEquals(10L, view.partyId());
        assertEquals("PTY-12345", view.partyCode());
        assertTrue(view.playing());
        assertEquals(15000L, view.positionMs());
        assertEquals(playingTrack, view.currentTrack());
        assertEquals(1, view.queue().size());
    }

    private static User user(Long id, String email, String name) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setName(name);
        return user;
    }

    private static PartyRoom activeParty(Long id, User dj, String joinCode) {
        PartyRoom party = new PartyRoom();
        party.setId(id);
        party.setDj(dj);
        party.setJoinCode(joinCode);
        return party;
    }
}