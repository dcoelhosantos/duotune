package br.com.duotune.service;

import br.com.duotune.dto.FusionCreateRequest;
import br.com.duotune.dto.PlaylistDetailsResponse;
import br.com.duotune.dto.PlaylistRequest;
import br.com.duotune.dto.PlaylistResponse;
import br.com.duotune.dto.TrackAddRequest;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.model.Duo;
import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.Playlist;
import br.com.duotune.model.User;
import br.com.duotune.repository.DuoRepository;
import br.com.duotune.repository.MultiTuneGroupRepository;
import br.com.duotune.repository.PlaylistRepository;
import br.com.duotune.repository.PlaylistTrackRepository;
import br.com.duotune.repository.TrackMetadataRepository;
import br.com.duotune.repository.UserRepository;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PlaylistServiceTest {

    private PlaylistRepository playlists;
    private PlaylistTrackRepository playlistTracks;
    private UserRepository users;
    private DuoRepository duos;
    private MultiTuneGroupRepository multiTuneGroups;
    private TrackMetadataRepository metadata;

    private Map<Long, Playlist> storedPlaylists;
    private Map<String, User> usersByEmail;
    private AtomicLong sequence;

    private User alice;
    private User bob;
    private User carol;
    private User outsider;

    @BeforeEach
    void setUp() {
        playlists = mock(PlaylistRepository.class);
        playlistTracks = mock(PlaylistTrackRepository.class);
        users = mock(UserRepository.class);
        duos = mock(DuoRepository.class);
        multiTuneGroups = mock(MultiTuneGroupRepository.class);
        metadata = mock(TrackMetadataRepository.class);

        storedPlaylists = new HashMap<>();
        usersByEmail = new HashMap<>();
        sequence = new AtomicLong(10L);

        alice = createUser(1L, "Alice", "alice@multitune.com");
        bob = createUser(2L, "Bob", "bob@multitune.com");
        carol = createUser(3L, "Carol", "carol@multitune.com");
        outsider = createUser(4L, "Outsider", "outsider@multitune.com");

        when(users.findByEmail(anyString())).thenAnswer(inv ->
                Optional.ofNullable(usersByEmail.get(inv.getArgument(0))));

        when(playlists.save(any(Playlist.class))).thenAnswer(inv -> {
            Playlist playlist = inv.getArgument(0);
            if (playlist.getId() == null) {
                playlist.setId(sequence.incrementAndGet());
                playlist.setCreatedAt(OffsetDateTime.of(2026, 12, 10, 12, 0, 0, 0, ZoneOffset.UTC).plusMinutes(playlist.getId()));
            }
            storedPlaylists.put(playlist.getId(), playlist);
            return playlist;
        });

        when(playlists.findById(anyLong())).thenAnswer(inv ->
                Optional.ofNullable(storedPlaylists.get(inv.getArgument(0))));
        when(playlists.findByIdAndLock(anyLong())).thenAnswer(inv ->
                Optional.ofNullable(storedPlaylists.get(inv.getArgument(0))));

        when(playlists.findAllByUserIdOrderByCreatedAtDesc(anyLong())).thenAnswer(inv -> {
            Long userId = inv.getArgument(0);
            return storedPlaylists.values().stream()
                    .filter(p -> p.getUser().getId().equals(userId))
                    .sorted(Comparator.comparing(Playlist::getCreatedAt).reversed())
                    .toList();
        });

        when(playlists.findAllByUserIdAndIsPublicOrderByCreatedAtDesc(anyLong(), anyBoolean())).thenAnswer(inv -> {
            Long userId = inv.getArgument(0);
            Boolean isPublic = inv.getArgument(1);
            return storedPlaylists.values().stream()
                    .filter(p -> p.getUser().getId().equals(userId) && isPublic.equals(p.getIsPublic()))
                    .sorted(Comparator.comparing(Playlist::getCreatedAt).reversed())
                    .toList();
        });

        when(playlists.findAllByUserIdInAndIsPublicTrueOrderByCreatedAtDesc(anyCollection())).thenAnswer(inv -> {
            Collection<Long> userIds = inv.getArgument(0);
            return storedPlaylists.values().stream()
                    .filter(p -> userIds.contains(p.getUser().getId()) && Boolean.TRUE.equals(p.getIsPublic()))
                    .sorted(Comparator.comparing(Playlist::getCreatedAt).reversed())
                    .toList();
        });

        when(playlistTracks.findFirstTracksByPlaylistIds(anyList())).thenReturn(List.of());
        when(playlistTracks.findAllByPlaylistIdOrderByPositionAsc(anyLong())).thenReturn(List.of());
        when(duos.findActiveDuoByUserId(anyLong())).thenReturn(Optional.empty());
        when(multiTuneGroups.findActiveByMemberUserId(anyLong())).thenReturn(Optional.empty());
    }

    private User createUser(Long id, String name, String email) {
        User user = new User();
        user.setId(id);
        user.setName(name);
        user.setEmail(email);
        usersByEmail.put(email, user);
        return user;
    }

    private PlaylistService serviceFor(String instance) {
        return new PlaylistService(playlists, playlistTracks, users, duos, multiTuneGroups, metadata, instance);
    }

    private MultiTuneGroup activeGroupWith(User... members) {
        MultiTuneGroup group = new MultiTuneGroup();
        group.setId(99L);
        group.setName("Galera MultiTune");
        group.setCreatedBy(members[0]);
        Instant now = Instant.parse("2026-12-10T12:00:00Z");
        for (int i = 0; i < members.length; i++) {
            group.addMember(members[i], now.plusSeconds(i));
        }
        assertTrue(group.isActive(), "Grupo de teste deve estar ativo com 3+ participantes");
        for (User member : members) {
            when(multiTuneGroups.findActiveByMemberUserId(member.getId())).thenReturn(Optional.of(group));
        }
        return group;
    }

    @Test
    void createPlaylistDefaultsToPublicWhenVisibilityIsOmittedAndAllowsPrivate() {
        PlaylistService service = serviceFor("multitune");

        PlaylistResponse defaultPublic = service.createPlaylist(new PlaylistRequest("  Churrasco  "), alice.getEmail());
        PlaylistResponse explicitPrivate = service.createPlaylist(new PlaylistRequest("Diário Musical", false), alice.getEmail());

        assertEquals("Churrasco", defaultPublic.name());
        assertEquals(Boolean.TRUE, defaultPublic.isPublic());
        assertEquals(alice.getId(), defaultPublic.ownerId());
        assertEquals("Alice", defaultPublic.ownerName());

        assertEquals("Diário Musical", explicitPrivate.name());
        assertEquals(Boolean.FALSE, explicitPrivate.isPublic());
        assertEquals(alice.getId(), explicitPrivate.ownerId());
    }

    @Test
    void getUserPlaylistsFiltersByAllPublicPrivateAndRejectsInvalidFilter() {
        PlaylistService service = serviceFor("multitune");
        service.createPlaylist(new PlaylistRequest("Pública 1", true), alice.getEmail());
        service.createPlaylist(new PlaylistRequest("Privada 1", false), alice.getEmail());
        service.createPlaylist(new PlaylistRequest("Pública 2", null), alice.getEmail());

        assertEquals(3, service.getUserPlaylists(alice.getEmail(), null).size());
        assertEquals(3, service.getUserPlaylists(alice.getEmail(), "all").size());

        List<PlaylistResponse> publicOnly = service.getUserPlaylists(alice.getEmail(), "public");
        assertEquals(2, publicOnly.size());
        assertTrue(publicOnly.stream().allMatch(p -> Boolean.TRUE.equals(p.isPublic())));

        List<PlaylistResponse> privateOnly = service.getUserPlaylists(alice.getEmail(), "private");
        assertEquals(1, privateOnly.size());
        assertEquals("Privada 1", privateOnly.get(0).name());
        assertEquals(Boolean.FALSE, privateOnly.get(0).isPublic());

        BusinessException invalid = assertThrows(BusinessException.class,
                () -> service.getUserPlaylists(alice.getEmail(), "friends"));
        assertEquals("INVALID_DATA", invalid.getCode());
    }

    @Test
    void multiTuneGroupMemberViewsPublicPlaylistButIsBlockedFromPrivatePlaylist() {
        PlaylistService service = serviceFor("multitune");
        activeGroupWith(alice, bob, carol);

        PlaylistResponse alicePublic = service.createPlaylist(new PlaylistRequest("Hits da Galera", true), alice.getEmail());
        PlaylistResponse alicePrivate = service.createPlaylist(new PlaylistRequest("Só Minha", false), alice.getEmail());

        // Dono vê pública e privada
        PlaylistDetailsResponse ownerPublicView = service.getPlaylistDetails(alicePublic.id(), alice.getEmail());
        assertEquals(Boolean.TRUE, ownerPublicView.isPublic());
        assertEquals("Alice", ownerPublicView.ownerName());

        PlaylistDetailsResponse ownerPrivateView = service.getPlaylistDetails(alicePrivate.id(), alice.getEmail());
        assertEquals(Boolean.FALSE, ownerPrivateView.isPublic());

        // Membro do mesmo grupo ativo vê a pública
        PlaylistDetailsResponse bobPublicView = service.getPlaylistDetails(alicePublic.id(), bob.getEmail());
        assertEquals(alicePublic.id(), bobPublicView.id());
        assertEquals(Boolean.TRUE, bobPublicView.isPublic());
        assertEquals("Alice", bobPublicView.ownerName());

        // Membro do mesmo grupo NÃO vê a privada
        BusinessException denied = assertThrows(BusinessException.class,
                () -> service.getPlaylistDetails(alicePrivate.id(), bob.getEmail()));
        assertEquals("UNAUTHORIZED_ACTION", denied.getCode());
    }

    @Test
    void multiTuneExternalUserIsBlockedFromPublicPlaylistOfAnotherGroup() {
        PlaylistService service = serviceFor("multitune");
        activeGroupWith(alice, bob, carol);

        PlaylistResponse alicePublic = service.createPlaylist(new PlaylistRequest("Aberta ao Grupo", true), alice.getEmail());

        BusinessException denied = assertThrows(BusinessException.class,
                () -> service.getPlaylistDetails(alicePublic.id(), outsider.getEmail()));
        assertEquals("UNAUTHORIZED_ACTION", denied.getCode());
    }

    @Test
    void multiTuneGroupPublicPlaylistsListsOnlyPublicPlaylistsOfOtherActiveGroupMembers() {
        PlaylistService service = serviceFor("multitune");
        activeGroupWith(alice, bob, carol);

        service.createPlaylist(new PlaylistRequest("Alice Pública", true), alice.getEmail());
        service.createPlaylist(new PlaylistRequest("Alice Privada", false), alice.getEmail());
        service.createPlaylist(new PlaylistRequest("Bob Pública", true), bob.getEmail());
        service.createPlaylist(new PlaylistRequest("Bob Privada", false), bob.getEmail());
        service.createPlaylist(new PlaylistRequest("Carol Pública", true), carol.getEmail());
        service.createPlaylist(new PlaylistRequest("Outsider Pública", true), outsider.getEmail());

        List<PlaylistResponse> visibleToAlice = service.getGroupPublicPlaylists(alice.getEmail());

        assertEquals(2, visibleToAlice.size());
        assertTrue(visibleToAlice.stream().allMatch(p -> Boolean.TRUE.equals(p.isPublic())));
        assertEquals(List.of("Carol Pública", "Bob Pública"),
                visibleToAlice.stream().map(PlaylistResponse::name).toList());
        assertEquals(List.of("Carol", "Bob"),
                visibleToAlice.stream().map(PlaylistResponse::ownerName).toList());
    }

    @Test
    void multiTuneGroupPublicPlaylistsReturnsEmptyWhenNotInActiveGroupOrOutsideMultiTune() {
        PlaylistService multiTuneService = serviceFor("multitune");
        multiTuneService.createPlaylist(new PlaylistRequest("Bob Pública", true), bob.getEmail());

        // Sem grupo ativo (ex.: ainda FORMING ou sem grupo) -> lista vazia
        assertTrue(multiTuneService.getGroupPublicPlaylists(alice.getEmail()).isEmpty());

        // Mesmo com grupo ativo no repositório, DuoTune e PartyTune não expõem playlists de grupo MultiTune
        activeGroupWith(alice, bob, carol);
        assertTrue(serviceFor("duotune").getGroupPublicPlaylists(alice.getEmail()).isEmpty());
        assertTrue(serviceFor("partytune").getGroupPublicPlaylists(alice.getEmail()).isEmpty());
    }

    @Test
    void ownerCanTogglePlaylistVisibilityAndNonOwnerCannotChangeVisibility() {
        PlaylistService service = serviceFor("multitune");
        activeGroupWith(alice, bob, carol);

        PlaylistResponse created = service.createPlaylist(new PlaylistRequest("Treino", true), alice.getEmail());
        assertEquals(Boolean.TRUE, created.isPublic());

        // Outro membro do grupo tenta tornar privada -> 403 UNAUTHORIZED_ACTION
        BusinessException nonOwnerDenied = assertThrows(BusinessException.class,
                () -> service.updatePlaylistVisibility(created.id(), bob.getEmail(), false));
        assertEquals("UNAUTHORIZED_ACTION", nonOwnerDenied.getCode());

        // Valor nulo -> INVALID_DATA
        BusinessException nullVisibility = assertThrows(BusinessException.class,
                () -> service.updatePlaylistVisibility(created.id(), alice.getEmail(), null));
        assertEquals("INVALID_DATA", nullVisibility.getCode());

        // Dono torna privada -> Bob perde acesso imediatamente
        PlaylistResponse madePrivate = service.updatePlaylistVisibility(created.id(), alice.getEmail(), false);
        assertEquals(Boolean.FALSE, madePrivate.isPublic());
        assertThrows(BusinessException.class, () -> service.getPlaylistDetails(created.id(), bob.getEmail()));

        // Dono volta para pública -> Bob recupera acesso
        PlaylistResponse madePublic = service.updatePlaylistVisibility(created.id(), alice.getEmail(), true);
        assertEquals(Boolean.TRUE, madePublic.isPublic());
        assertEquals(created.id(), service.getPlaylistDetails(created.id(), bob.getEmail()).id());
    }

    @Test
    void ownerCanUpdateVisibilityViaUpdatePlaylistAndNonOwnerCannotMutatePublicPlaylist() {
        PlaylistService service = serviceFor("multitune");
        activeGroupWith(alice, bob, carol);

        PlaylistResponse created = service.createPlaylist(new PlaylistRequest("Viagem", true), alice.getEmail());

        service.updatePlaylist(created.id(), alice.getEmail(), "Viagem 2026", "Trilha da estrada", false);
        PlaylistDetailsResponse updated = service.getPlaylistDetails(created.id(), alice.getEmail());
        assertEquals("Viagem 2026", updated.name());
        assertEquals("Trilha da estrada", updated.description());
        assertEquals(Boolean.FALSE, updated.isPublic());

        // Reabre para o grupo e verifica que Bob ainda não pode editar, adicionar, remover ou excluir
        service.updatePlaylistVisibility(created.id(), alice.getEmail(), true);

        assertEquals("UNAUTHORIZED_ACTION", assertThrows(BusinessException.class,
                () -> service.updatePlaylist(created.id(), bob.getEmail(), "Hack", null, false)).getCode());
        assertEquals("UNAUTHORIZED_ACTION", assertThrows(BusinessException.class,
                () -> service.addTrackToPlaylist(created.id(),
                        new TrackAddRequest("sp-1", "Faixa", "Artista", null), bob.getEmail())).getCode());
        assertEquals("UNAUTHORIZED_ACTION", assertThrows(BusinessException.class,
                () -> service.removeTrackFromPlaylist(created.id(), "sp-1", bob.getEmail())).getCode());
        assertEquals("UNAUTHORIZED_ACTION", assertThrows(BusinessException.class,
                () -> service.deletePlaylist(created.id(), bob.getEmail())).getCode());
    }

    @Test
    void duoTunePreservesActivePartnerAccessToPlaylists() {
        PlaylistService duoService = serviceFor("duotune");
        Duo duo = new Duo();
        duo.setId(50L);
        duo.setUser1(alice);
        duo.setUser2(bob);
        when(duos.findActiveDuoByUserId(bob.getId())).thenReturn(Optional.of(duo));

        PlaylistResponse alicePlaylist = duoService.createPlaylist(new PlaylistRequest("Nossas Músicas"), alice.getEmail());

        PlaylistDetailsResponse partnerView = duoService.getPlaylistDetails(alicePlaylist.id(), bob.getEmail());
        assertEquals(alicePlaylist.id(), partnerView.id());
        assertEquals(1, duoService.getDuoPlaylists(bob.getEmail()).size());

        // Terceiro fora do Duo continua bloqueado
        assertEquals("UNAUTHORIZED_ACTION", assertThrows(BusinessException.class,
                () -> duoService.getPlaylistDetails(alicePlaylist.id(), outsider.getEmail())).getCode());
    }

    @Test
    void partyTuneRestrictsPlaylistDetailsStrictlyToOwner() {
        PlaylistService partyService = serviceFor("partytune");
        activeGroupWith(alice, bob, carol);

        PlaylistResponse djPlaylist = partyService.createPlaylist(new PlaylistRequest("Set da Festa", true), alice.getEmail());

        assertEquals(djPlaylist.id(), partyService.getPlaylistDetails(djPlaylist.id(), alice.getEmail()).id());
        assertEquals("UNAUTHORIZED_ACTION", assertThrows(BusinessException.class,
                () -> partyService.getPlaylistDetails(djPlaylist.id(), bob.getEmail())).getCode());
    }

    @Test
    void duoPlaylistsEndpointIsRestrictedToDuoTuneAndCannotBypassMultiTunePrivacy() {
        Duo duo = new Duo();
        duo.setId(51L);
        duo.setUser1(alice);
        duo.setUser2(outsider);
        when(duos.findActiveDuoByUserId(outsider.getId())).thenReturn(Optional.of(duo));

        PlaylistService multiTuneService = serviceFor("multitune");
        activeGroupWith(alice, bob, carol);
        multiTuneService.createPlaylist(new PlaylistRequest("Alice Privada", false), alice.getEmail());
        multiTuneService.createPlaylist(new PlaylistRequest("Alice Pública", true), alice.getEmail());

        // Mesmo com um Duo ativo no banco, /duo/list é bloqueado no MultiTune e no PartyTune
        assertEquals("UNAUTHORIZED_ACTION", assertThrows(BusinessException.class,
                () -> multiTuneService.getDuoPlaylists(outsider.getEmail())).getCode());
        assertEquals("UNAUTHORIZED_ACTION", assertThrows(BusinessException.class,
                () -> serviceFor("partytune").getDuoPlaylists(outsider.getEmail())).getCode());
        verify(duos, never()).findActiveDuoByUserId(anyLong());

        // No MultiTune, apenas membros do mesmo grupo ativo veem somente as playlists públicas via /group/list
        assertTrue(multiTuneService.getGroupPublicPlaylists(outsider.getEmail()).isEmpty());
        List<PlaylistResponse> bobGroupView = multiTuneService.getGroupPublicPlaylists(bob.getEmail());
        assertEquals(1, bobGroupView.size());
        assertEquals("Alice Pública", bobGroupView.get(0).name());
        assertEquals(Boolean.TRUE, bobGroupView.get(0).isPublic());
    }

    @Test
    void fusionPlaylistEndpointIsRestrictedToDuoTune() {
        FusionCreateRequest request = new FusionCreateRequest(
                "Nossa Fusão",
                1,
                List.of(new TrackAddRequest("sp-1", "Faixa 1", "Artista 1", null)),
                List.of(new TrackAddRequest("sp-2", "Faixa 2", "Artista 2", null)));

        assertEquals("UNAUTHORIZED_ACTION", assertThrows(BusinessException.class,
                () -> serviceFor("multitune").createFusionPlaylist(request, alice.getEmail())).getCode());
        assertEquals("UNAUTHORIZED_ACTION", assertThrows(BusinessException.class,
                () -> serviceFor("partytune").createFusionPlaylist(request, alice.getEmail())).getCode());

        PlaylistDetailsResponse createdInDuoTune = serviceFor("duotune").createFusionPlaylist(request, alice.getEmail());
        assertEquals("Nossa Fusão", createdInDuoTune.name());
        assertEquals(Boolean.TRUE, createdInDuoTune.isFusion());
    }
}
