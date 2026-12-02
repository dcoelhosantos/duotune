package br.com.duotune.service;

import br.com.duotune.dto.PartyGuestDtos.JoinRequest;
import br.com.duotune.dto.PartyGuestDtos.SessionResponse;
import br.com.duotune.dto.PartyRoomDtos.CloseRoomRequest;
import br.com.duotune.dto.PartyRoomDtos.CloseRoomResponse;
import br.com.duotune.dto.RoomDtos.AddTrackRequest;
import br.com.duotune.dto.RoomDtos.PlaybackRequest;
import br.com.duotune.dto.RoomDtos.ReadyRequest;
import br.com.duotune.dto.RoomDtos.State;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.framework.model.ExperienceRecordType;
import br.com.duotune.framework.model.GroupParticipant;
import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.framework.model.ParticipantRole;
import br.com.duotune.framework.policy.ExperienceRecordingPolicy;
import br.com.duotune.framework.policy.ParticipantLinkPolicy;
import br.com.duotune.instance.partytune.PartyTuneExperienceRecordingPolicy;
import br.com.duotune.instance.partytune.PartyTuneMusicRoomPolicy;
import br.com.duotune.integration.room.RoomPublisher;
import br.com.duotune.model.PartyRoom;
import br.com.duotune.model.PartyRoomPlayedTrack;
import br.com.duotune.model.Playlist;
import br.com.duotune.model.PlaylistTrack;
import br.com.duotune.model.User;
import br.com.duotune.port.music.TrackCatalog;
import br.com.duotune.port.room.RoomSessionAccess;
import br.com.duotune.port.room.RoomStatePersistence;
import br.com.duotune.repository.PartyRoomPlayedTrackRepository;
import br.com.duotune.repository.PartyRoomRepository;
import br.com.duotune.repository.PlaylistRepository;
import br.com.duotune.repository.PlaylistTrackRepository;
import br.com.duotune.repository.UserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class PartyFinalPlaylistTest {
    private static final String DJ_EMAIL = "dj@partytune.com";
    private static final String CLIENT_ID = "11111111-1111-1111-1111-111111111111";
    private static final String TRACK_1 = "4cOdK2wGLETKBW3PvgPWqT";
    private static final String TRACK_2 = "7GhIk7Il098yCjg4BQjzvb";
    private static final String TRACK_3 = "3n3Ppam7vgaVa1iaRUc9Lp";

    private UserRepository users;
    private PartyRoomRepository parties;
    private PartyRoomPlayedTrackRepository playedTracks;
    private PlaylistRepository playlists;
    private PlaylistTrackRepository playlistTracks;
    private PartyGuestSessionService guestSessions;
    private RoomService roomService;
    private User dj;
    private PartyRoom party;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        parties = mock(PartyRoomRepository.class);
        playedTracks = mock(PartyRoomPlayedTrackRepository.class);
        playlists = mock(PlaylistRepository.class);
        playlistTracks = mock(PlaylistTrackRepository.class);
        guestSessions = mock(PartyGuestSessionService.class);
        roomService = mock(RoomService.class);

        dj = new User();
        dj.setId(1L);
        dj.setEmail(DJ_EMAIL);
        dj.setName("DJ Joadson");

        party = new PartyRoom();
        party.setId(77L);
        party.setDj(dj);
        party.setJoinCode("PTY-9K2M4");

        when(users.findByEmail(DJ_EMAIL)).thenReturn(Optional.of(dj));
        when(parties.findByDj_IdAndActiveTrue(1L)).thenReturn(Optional.of(party));
        when(parties.save(any(PartyRoom.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(playlists.save(any(Playlist.class))).thenAnswer(invocation -> {
            Playlist saved = invocation.getArgument(0);
            if (saved.getId() == null) saved.setId(500L);
            return saved;
        });
        when(playlistTracks.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @SuppressWarnings("unchecked")
    void roomServiceRecordsOnlyTracksThatActuallyPlayedAndDeduplicatesRepeats() {
        ParticipantLinkPolicy linkPolicy = mock(ParticipantLinkPolicy.class);
        RoomPublisher publisher = mock(RoomPublisher.class);
        RoomSessionAccess access = mock(RoomSessionAccess.class);
        TrackCatalog catalog = mock(TrackCatalog.class);
        RoomPlaylistService roomPlaylists = mock(RoomPlaylistService.class);

        AtomicReference<RoomStatePersistence.Snapshot> lastSnapshot = new AtomicReference<>();
        RoomStatePersistence persistence = new RoomStatePersistence() {
            @Override
            public Optional<Snapshot> load(Long roomId) {
                return Optional.ofNullable(lastSnapshot.get());
            }

            @Override
            public void save(Long roomId, Snapshot snapshot) {
                lastSnapshot.set(snapshot);
            }
        };

        ObjectProvider<RoomStatePersistence> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(persistence);
        RoomStore store = new RoomStore(provider);
        RoomService realRoomService = new RoomService(
                users, linkPolicy, new PartyTuneMusicRoomPolicy(), publisher, access, catalog, roomPlaylists, store);

        ParticipantGroup group = new ParticipantGroup(77L, List.of(
                new GroupParticipant(1L, "DJ Joadson", null, ParticipantRole.HOST)));
        when(linkPolicy.findActiveGroupFor(1L)).thenReturn(Optional.of(group));
        when(publisher.isRoomDestination(77L, "/topic/duos/77/room")).thenReturn(true);
        when(access.isSessionActive("dj-session")).thenReturn(true);
        when(access.isClientActive(1L, CLIENT_ID)).thenReturn(true);

        TrackCatalog.Track t1 = new TrackCatalog.Track(TRACK_1, "Song One", "Artist A", "https://img/1.jpg", 180000L);
        TrackCatalog.Track t2 = new TrackCatalog.Track(TRACK_2, "Song Two", "Artist B", "https://img/2.jpg", 200000L);
        TrackCatalog.Track t3 = new TrackCatalog.Track(TRACK_3, "Song Three", "Artist C", "https://img/3.jpg", 210000L);
        when(catalog.track(DJ_EMAIL, TRACK_1)).thenReturn(t1);
        when(catalog.track(DJ_EMAIL, TRACK_2)).thenReturn(t2);
        when(catalog.track(DJ_EMAIL, TRACK_3)).thenReturn(t3);

        realRoomService.subscribe(DJ_EMAIL, "/topic/duos/77/room", "dj-session", "sub-1");
        realRoomService.readiness(DJ_EMAIL, new ReadyRequest(CLIENT_ID, true));
        realRoomService.addTrack(DJ_EMAIL, new AddTrackRequest(TRACK_1));
        realRoomService.addTrack(DJ_EMAIL, new AddTrackRequest(TRACK_1));
        realRoomService.addTrack(DJ_EMAIL, new AddTrackRequest(TRACK_2));
        State queued = realRoomService.addTrack(DJ_EMAIL, new AddTrackRequest(TRACK_3));

        // Nenhuma faixa tocou ainda
        assertTrue(lastSnapshot.get().playedTracks().isEmpty());

        // Toca TRACK_1
        State playingFirst = realRoomService.playback(DJ_EMAIL,
                new PlaybackRequest("PLAY", null, queued.playback().revision()));
        // Pula para a repetição de TRACK_1 (enquanto tocando) -> não duplica
        State playingRepeat = realRoomService.playback(DJ_EMAIL,
                new PlaybackRequest("NEXT", null, playingFirst.playback().revision()));
        // Pula para TRACK_2 (enquanto tocando) -> registra TRACK_2
        State playingSecond = realRoomService.playback(DJ_EMAIL,
                new PlaybackRequest("NEXT", null, playingRepeat.playback().revision()));
        // Pausa antes de chegar em TRACK_3
        realRoomService.playback(DJ_EMAIL,
                new PlaybackRequest("PAUSE", null, playingSecond.playback().revision()));

        realRoomService.closePartyRoom(77L);

        List<String> playedIds = lastSnapshot.get().playedTracks().stream()
                .map(TrackCatalog.Track::id)
                .toList();
        assertEquals(List.of(TRACK_1, TRACK_2), playedIds);
    }

    @Test
    @SuppressWarnings("unchecked")
    void closeCreatesInternalPlaylistWithDefaultNameAndDeduplicatedPlayedTracks() {
        PartyRoomService service = createService(new PartyTuneExperienceRecordingPolicy());
        when(playedTracks.findAllByPartyRoom_IdOrderByPositionAsc(77L)).thenReturn(List.of(
                new PartyRoomPlayedTrack(party, 0, TRACK_1, "Song One", "Artist A", "https://img/1.jpg", 180000L),
                new PartyRoomPlayedTrack(party, 1, TRACK_1, "Song One", "Artist A", "https://img/1.jpg", 180000L),
                new PartyRoomPlayedTrack(party, 2, TRACK_2, "Song Two", "Artist B", "https://img/2.jpg", 200000L)));

        CloseRoomResponse response = service.close(DJ_EMAIL, null);

        assertFalse(response.party().active());
        assertNotNull(response.finalPlaylist());
        assertEquals(500L, response.finalPlaylist().id());
        assertEquals(500L, response.party().finalPlaylistId());
        assertEquals(2, response.playedTracksCount());
        assertTrue(response.finalPlaylist().name().startsWith("Festa PTY-9K2M4 · "));
        assertEquals("https://img/1.jpg", response.finalPlaylist().coverImageUrl());

        ArgumentCaptor<List<PlaylistTrack>> tracksCaptor = ArgumentCaptor.forClass(List.class);
        verify(playlistTracks).saveAll(tracksCaptor.capture());
        List<PlaylistTrack> savedTracks = new ArrayList<>(tracksCaptor.getValue());
        assertEquals(2, savedTracks.size());
        assertEquals(TRACK_1, savedTracks.get(0).getTrackSpotifyId());
        assertEquals(1, savedTracks.get(0).getPosition());
        assertEquals(TRACK_2, savedTracks.get(1).getTrackSpotifyId());
        assertEquals(2, savedTracks.get(1).getPosition());
        verify(roomService).closePartyRoom(77L);
        verify(guestSessions).revokeForParty(77L);
    }

    @Test
    void closeAllowsDjToCustomizeFinalPlaylistName() {
        PartyRoomService service = createService(new PartyTuneExperienceRecordingPolicy());
        when(playedTracks.findAllByPartyRoom_IdOrderByPositionAsc(77L)).thenReturn(List.of(
                new PartyRoomPlayedTrack(party, 0, TRACK_1, "Song One", "Artist A", null, 180000L)));

        CloseRoomResponse response = service.close(DJ_EMAIL, new CloseRoomRequest("  Aniversário do Grupo 09  "));

        assertNotNull(response.finalPlaylist());
        assertEquals("Aniversário do Grupo 09", response.finalPlaylist().name());
        assertEquals(1, response.playedTracksCount());
    }

    @Test
    void closeWithoutPlayedTracksEndsPartyNormallyWithoutCreatingEmptyPlaylist() {
        PartyRoomService service = createService(new PartyTuneExperienceRecordingPolicy());
        when(playedTracks.findAllByPartyRoom_IdOrderByPositionAsc(77L)).thenReturn(List.of());

        CloseRoomResponse response = service.close(DJ_EMAIL, null);

        assertFalse(response.party().active());
        assertNull(response.finalPlaylist());
        assertNull(response.party().finalPlaylistId());
        assertEquals(0, response.playedTracksCount());
        verifyNoInteractions(playlists, playlistTracks);
        verify(roomService).closePartyRoom(77L);
        verify(guestSessions).revokeForParty(77L);
    }

    @Test
    void closeSkipsPlaylistCreationWhenPolicyDoesNotSupportFinalQueuePlaylist() {
        ExperienceRecordingPolicy policyWithoutFinalPlaylist = type -> type != ExperienceRecordType.FINAL_QUEUE_PLAYLIST;
        PartyRoomService service = createService(policyWithoutFinalPlaylist);
        when(playedTracks.findAllByPartyRoom_IdOrderByPositionAsc(77L)).thenReturn(List.of(
                new PartyRoomPlayedTrack(party, 0, TRACK_1, "Song One", "Artist A", null, 180000L)));

        CloseRoomResponse response = service.close(DJ_EMAIL, null);

        assertFalse(response.party().active());
        assertNull(response.finalPlaylist());
        assertNull(response.party().finalPlaylistId());
        verifyNoInteractions(playlists, playlistTracks);
    }

    @Test
    @SuppressWarnings("unchecked")
    void participantChangeEventPublishesUpdatedMembersImmediatelyAndReadinessRenewalSkipsExtraPersist() {
        ParticipantLinkPolicy linkPolicy = mock(ParticipantLinkPolicy.class);
        RoomPublisher publisher = mock(RoomPublisher.class);
        RoomSessionAccess access = mock(RoomSessionAccess.class);
        TrackCatalog catalog = mock(TrackCatalog.class);
        RoomPlaylistService roomPlaylists = mock(RoomPlaylistService.class);
        RoomStatePersistence persistence = mock(RoomStatePersistence.class);
        when(persistence.load(77L)).thenReturn(Optional.empty());

        ObjectProvider<RoomStatePersistence> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(persistence);
        RoomStore store = new RoomStore(provider);
        RoomService realRoomService = new RoomService(
                users, linkPolicy, new PartyTuneMusicRoomPolicy(), publisher, access, catalog, roomPlaylists, store);

        ParticipantGroup initialGroup = new ParticipantGroup(77L, List.of(
                new GroupParticipant(1L, "DJ Joadson", null, ParticipantRole.HOST)));
        ParticipantGroup withGuest = new ParticipantGroup(77L, List.of(
                new GroupParticipant(1L, "DJ Joadson", null, ParticipantRole.HOST),
                new GroupParticipant(null, "Convidado VIP", null, ParticipantRole.GUEST)));

        when(linkPolicy.findActiveGroupFor(1L)).thenReturn(Optional.of(initialGroup));
        when(publisher.isRoomDestination(77L, "/topic/duos/77/room")).thenReturn(true);
        when(access.isSessionActive("dj-session")).thenReturn(true);
        when(access.isClientActive(1L, CLIENT_ID)).thenReturn(true);

        realRoomService.subscribe(DJ_EMAIL, "/topic/duos/77/room", "dj-session", "sub-1");
        realRoomService.readiness(DJ_EMAIL, new ReadyRequest(CLIENT_ID, true));
        verify(persistence, times(1)).save(eq(77L), any());

        // Renovação de lease do mesmo clientId não deve acionar persistência extra.
        realRoomService.readiness(DJ_EMAIL, new ReadyRequest(CLIENT_ID, true));
        verify(persistence, times(1)).save(eq(77L), any());

        // Quando um convidado entra, o RoomService publica os membros atualizados imediatamente.
        when(linkPolicy.findActiveGroupFor(1L)).thenReturn(Optional.of(withGuest));
        clearInvocations(publisher);
        realRoomService.onPartyParticipantsChanged(new PartyParticipantsChangedEvent(77L));

        ArgumentCaptor<State> stateCaptor = ArgumentCaptor.forClass(State.class);
        verify(publisher).publish(eq(77L), stateCaptor.capture());
        assertEquals(2, stateCaptor.getValue().members().size());
        assertEquals("Convidado VIP", stateCaptor.getValue().members().get(1).name());
    }

    @Test
    @SuppressWarnings("unchecked")
    void advancePlaybackMovesToNextTrackEvenWhenTrackFinishesRightBeforePause() {
        ParticipantLinkPolicy linkPolicy = mock(ParticipantLinkPolicy.class);
        RoomPublisher publisher = mock(RoomPublisher.class);
        RoomSessionAccess access = mock(RoomSessionAccess.class);
        TrackCatalog catalog = mock(TrackCatalog.class);
        RoomPlaylistService roomPlaylists = mock(RoomPlaylistService.class);

        ObjectProvider<RoomStatePersistence> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        RoomStore store = new RoomStore(provider);
        RoomService realRoomService = new RoomService(
                users, linkPolicy, new PartyTuneMusicRoomPolicy(), publisher, access, catalog, roomPlaylists, store);

        ParticipantGroup group = new ParticipantGroup(77L, List.of(
                new GroupParticipant(1L, "DJ Joadson", null, ParticipantRole.HOST)));
        when(linkPolicy.findActiveGroupFor(1L)).thenReturn(Optional.of(group));
        when(publisher.isRoomDestination(77L, "/topic/duos/77/room")).thenReturn(true);
        when(access.isSessionActive("dj-session")).thenReturn(true);
        when(access.isClientActive(1L, CLIENT_ID)).thenReturn(true);

        TrackCatalog.Track shortTrack = new TrackCatalog.Track(TRACK_1, "Short", "Artist A", null, 1L);
        TrackCatalog.Track nextTrack = new TrackCatalog.Track(TRACK_2, "Next", "Artist B", null, 200000L);
        when(catalog.track(DJ_EMAIL, TRACK_1)).thenReturn(shortTrack);
        when(catalog.track(DJ_EMAIL, TRACK_2)).thenReturn(nextTrack);

        realRoomService.subscribe(DJ_EMAIL, "/topic/duos/77/room", "dj-session", "sub-1");
        realRoomService.readiness(DJ_EMAIL, new ReadyRequest(CLIENT_ID, true));
        realRoomService.addTrack(DJ_EMAIL, new AddTrackRequest(TRACK_1));
        State queued = realRoomService.addTrack(DJ_EMAIL, new AddTrackRequest(TRACK_2));
        realRoomService.playback(DJ_EMAIL, new PlaybackRequest("PLAY", null, queued.playback().revision()));

        // Garante que a faixa de 1ms já atingiu durationMs antes do avanço automático.
        try {
            Thread.sleep(10);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        realRoomService.advancePlayback();

        State afterAdvance = realRoomService.roomStateForParty(group);
        assertEquals(1, afterAdvance.queue().size());
        assertEquals(TRACK_2, afterAdvance.queue().get(0).track().id());
        assertTrue(afterAdvance.playback().playing());
        assertEquals(0L, afterAdvance.playback().positionMs());
    }

    @Test
    void guestJoinEnforcesConfiguredMaxGuestsPerPartyAndFreesSlotWhenGuestLeaves() {
        when(parties.findByJoinCodeIgnoreCaseAndActiveTrue("PTY-9K2M4")).thenReturn(Optional.of(party));
        PartyGuestSessionService service = new PartyGuestSessionService(parties);
        assertEquals(32, service.maxGuestsPerParty());

        SessionResponse firstGuest = null;
        for (int index = 1; index <= 32; index++) {
            SessionResponse response = service.join(new JoinRequest("PTY-9K2M4", "Convidado " + index));
            if (index == 1) firstGuest = response;
        }
        assertEquals(32, service.participantsForParty(party.getId()).size());

        BusinessException full = assertThrows(BusinessException.class,
                () -> service.join(new JoinRequest("PTY-9K2M4", "Convidado 33")));
        assertEquals("PARTY_FULL", full.getCode());
        assertTrue(full.getMessage().contains("32"));

        service.leave(firstGuest.accessToken());
        assertEquals(31, service.participantsForParty(party.getId()).size());

        SessionResponse replacement = service.join(new JoinRequest("PTY-9K2M4", "Convidado 33"));
        assertNotNull(replacement.accessToken());
        assertEquals(32, service.participantsForParty(party.getId()).size());
    }

    private PartyRoomService createService(ExperienceRecordingPolicy policy) {
        return new PartyRoomService(users, parties, playedTracks, playlists, playlistTracks,
                guestSessions, roomService, policy);
    }
}
