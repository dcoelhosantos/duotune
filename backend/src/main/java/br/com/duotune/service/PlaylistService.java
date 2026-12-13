package br.com.duotune.service;

import br.com.duotune.dto.FusionCreateRequest;
import br.com.duotune.dto.PlaylistDetailsResponse;
import br.com.duotune.dto.PlaylistRequest;
import br.com.duotune.dto.PlaylistResponse;
import br.com.duotune.dto.PlaylistTrackResponse;
import br.com.duotune.dto.TrackAddRequest;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.model.Duo;
import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.Playlist;
import br.com.duotune.model.PlaylistTrack;
import br.com.duotune.model.User;
import br.com.duotune.model.TrackMetadata;
import br.com.duotune.repository.MultiTuneGroupRepository;
import br.com.duotune.repository.TrackMetadataRepository;
import br.com.duotune.repository.DuoRepository;
import br.com.duotune.repository.PlaylistRepository;
import br.com.duotune.repository.PlaylistTrackRepository;
import br.com.duotune.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class PlaylistService {

    private final PlaylistRepository playlistRepository;
    private final PlaylistTrackRepository playlistTrackRepository;
    private final UserRepository userRepository;
    private final DuoRepository duoRepository;
    private final MultiTuneGroupRepository multiTuneGroupRepository;
    private final TrackMetadataRepository metadata;
    private final String frameworkInstance;

    @Autowired
    public PlaylistService(PlaylistRepository playlistRepository, PlaylistTrackRepository playlistTrackRepository,
            UserRepository userRepository, DuoRepository duoRepository,
            MultiTuneGroupRepository multiTuneGroupRepository, TrackMetadataRepository metadata,
            @Value("${framework.instance:duotune}") String frameworkInstance) {
        this.playlistRepository = playlistRepository;
        this.playlistTrackRepository = playlistTrackRepository;
        this.userRepository = userRepository;
        this.duoRepository = duoRepository;
        this.multiTuneGroupRepository = multiTuneGroupRepository;
        this.metadata = metadata;
        this.frameworkInstance = frameworkInstance == null ? "duotune" : frameworkInstance.trim().toLowerCase(Locale.ROOT);
    }

    public PlaylistService(PlaylistRepository playlistRepository, PlaylistTrackRepository playlistTrackRepository,
            UserRepository userRepository, DuoRepository duoRepository,
            TrackMetadataRepository metadata) {
        this(playlistRepository, playlistTrackRepository, userRepository, duoRepository, null, metadata, "duotune");
    }

    private boolean isDuoTune() {
        return "duotune".equals(frameworkInstance);
    }

    private boolean isMultiTune() {
        return "multitune".equals(frameworkInstance);
    }

    private Long savedDuration(String id) {
        return metadata.findById(id).map(TrackMetadata::getDurationMs)
                .filter(duration -> duration > 0).orElse(null);
    }

    private User getAuthenticatedUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("USER_NOT_FOUND", "Usuário não encontrado."));
    }

    @Transactional
    public PlaylistResponse createPlaylist(PlaylistRequest request, String email) {
        User user = getAuthenticatedUser(email);

        Playlist playlist = new Playlist();
        playlist.setUser(user);
        playlist.setName(request.name() != null ? request.name().trim() : "Playlist Sem Nome");
        playlist.setIsFusion(false);
        playlist.setIsPublic(request.isPublic() == null ? Boolean.TRUE : request.isPublic());

        Playlist saved = playlistRepository.save(playlist);

        return PlaylistResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public List<PlaylistResponse> getUserPlaylists(String email) {
        return getUserPlaylists(email, null);
    }

    @Transactional(readOnly = true)
    public List<PlaylistResponse> getUserPlaylists(String email, String visibility) {
        User user = getAuthenticatedUser(email);
        if (visibility == null || visibility.isBlank() || "all".equalsIgnoreCase(visibility.trim())) {
            return playlistResponses(playlistRepository.findAllByUserIdOrderByCreatedAtDesc(user.getId()));
        }
        String normalized = visibility.trim().toLowerCase(Locale.ROOT);
        if ("public".equals(normalized)) {
            return playlistResponses(
                    playlistRepository.findAllByUserIdAndIsPublicOrderByCreatedAtDesc(user.getId(), Boolean.TRUE));
        }
        if ("private".equals(normalized)) {
            return playlistResponses(
                    playlistRepository.findAllByUserIdAndIsPublicOrderByCreatedAtDesc(user.getId(), Boolean.FALSE));
        }
        throw new BusinessException("INVALID_DATA", "Filtro de visibilidade inválido. Use all, public ou private.");
    }

    @Transactional
    public void addTrackToPlaylist(Long playlistId, TrackAddRequest request, String email) {
        User user = getAuthenticatedUser(email);

        Playlist playlist = playlistRepository.findByIdAndLock(playlistId)
                .orElseThrow(() -> new BusinessException("PLAYLIST_NOT_FOUND", "Playlist não encontrada."));

        // Regra: Impedir adição em playlist de outro usuário
        if (!playlist.getUser().getId().equals(user.getId())) {
            throw new BusinessException("UNAUTHORIZED_ACTION",
                    "Você não tem permissão para adicionar músicas nesta playlist.");
        }

        // Regra: Tratar duplicidade de faixas
        if (playlistTrackRepository.existsByPlaylistIdAndTrackSpotifyId(playlistId, request.trackSpotifyId())) {
            throw new BusinessException("TRACK_ALREADY_EXISTS", "Esta música já está na playlist.");
        }

        int nextPosition = playlistTrackRepository.findMaxPositionByPlaylistId(playlistId) + 1;

        PlaylistTrack track = new PlaylistTrack();
        track.setPlaylist(playlist);
        track.setTrackSpotifyId(request.trackSpotifyId());
        track.setAddedByUser(user);
        track.setPosition(nextPosition);
        track.setTitle(request.title());
        track.setArtist(request.artist());
        track.setImageUrl(request.imageUrl());
        track.setDurationMs(savedDuration(request.trackSpotifyId()));

        playlistTrackRepository.save(track);
    }

    @Transactional(readOnly = true)
    public List<Long> getPlaylistsContainingTrack(String trackSpotifyId, String email) {
        User user = getAuthenticatedUser(email);
        return playlistTrackRepository.findPlaylistIdsByUserIdAndTrackId(user.getId(), trackSpotifyId);
    }

    @Transactional(readOnly = true)
    public PlaylistDetailsResponse getPlaylistDetails(Long playlistId, String email) {
        User user = getAuthenticatedUser(email);

        Playlist playlist = playlistRepository.findById(playlistId)
                .orElseThrow(() -> new BusinessException("PLAYLIST_NOT_FOUND", "Playlist não encontrada."));

        // Validação de segurança:
        // - Dono sempre acessa (pública ou privada).
        // - No MultiTune, membros do mesmo grupo ativo (3–10) acessam apenas playlists públicas.
        // - No DuoTune, o parceiro do Duo ativo acessa as playlists do par.
        boolean isOwner = playlist.getUser().getId().equals(user.getId());
        boolean canViewShared = false;

        if (!isOwner) {
            if (isMultiTune() && multiTuneGroupRepository != null) {
                if (Boolean.TRUE.equals(playlist.getIsPublic())) {
                    canViewShared = multiTuneGroupRepository.findActiveByMemberUserId(user.getId())
                            .map(group -> group.containsUser(playlist.getUser().getId()))
                            .orElse(false);
                }
            } else if (isDuoTune()) {
                Optional<Duo> activeDuoOpt = duoRepository.findActiveDuoByUserId(user.getId());

                if (activeDuoOpt.isPresent()) {
                    Duo activeDuo = activeDuoOpt.get();
                    Long partnerId = activeDuo.getUser1().getId().equals(user.getId())
                            ? activeDuo.getUser2().getId()
                            : activeDuo.getUser1().getId();

                    if (playlist.getUser().getId().equals(partnerId)) {
                        canViewShared = true;
                    }
                }
            }
        }

        if (!isOwner && !canViewShared) {
            throw new BusinessException("UNAUTHORIZED_ACTION", "Você não tem permissão para acessar esta playlist.");
        }

        List<PlaylistTrackResponse> trackResponses = playlistTrackRepository
                .findAllByPlaylistIdOrderByPositionAsc(playlistId)
                .stream()
                .map(pt -> new PlaylistTrackResponse(
                        pt.getTrackSpotifyId(),
                        pt.getPosition(),
                        pt.getAddedAt(),
                        pt.getTitle(),
                        pt.getArtist(),
                        pt.getImageUrl(),
                        pt.getDurationMs()))
                .toList();

        return new PlaylistDetailsResponse(
                playlist.getId(),
                playlist.getName(),
                playlist.getIsFusion(),
                playlist.getIsPublic() == null ? Boolean.TRUE : playlist.getIsPublic(),
                playlist.getCreatedAt(),
                trackResponses,
                playlist.getDescription(),
                playlist.getUser().getId(),
                playlist.getUser().getName());
    }

    @Transactional
    public void removeTrackFromPlaylist(Long playlistId, String trackSpotifyId, String email) {
        User user = getAuthenticatedUser(email);

        Playlist playlist = playlistRepository.findById(playlistId)
                .orElseThrow(() -> new BusinessException("PLAYLIST_NOT_FOUND", "Playlist não encontrada."));

        // Validação de segurança: apenas o dono pode alterar a playlist
        if (!playlist.getUser().getId().equals(user.getId())) {
            throw new BusinessException("UNAUTHORIZED_ACTION",
                    "Você não tem permissão para remover músicas desta playlist.");
        }

        PlaylistTrack trackToRemove = playlistTrackRepository
                .findByPlaylistIdAndTrackSpotifyId(playlistId, trackSpotifyId)
                .orElseThrow(
                        () -> new BusinessException("TRACK_NOT_FOUND", "A música informada não está nesta playlist."));

        playlistTrackRepository.delete(trackToRemove);
    }

    @Transactional
    public void deletePlaylist(Long playlistId, String email) {
        User user = getAuthenticatedUser(email);

        Playlist playlist = playlistRepository.findById(playlistId)
                .orElseThrow(() -> new BusinessException("PLAYLIST_NOT_FOUND", "Playlist não encontrada."));

        if (!playlist.getUser().getId().equals(user.getId())) {
            throw new BusinessException("UNAUTHORIZED_ACTION", "Você não tem permissão para excluir esta playlist.");
        }

        playlistTrackRepository.deleteAll(playlistTrackRepository.findAllByPlaylistIdOrderByPositionAsc(playlistId));
        playlistRepository.delete(playlist);
    }

    @Transactional
    public void updatePlaylist(Long playlistId, String email, String newName, String newDescription) {
        updatePlaylist(playlistId, email, newName, newDescription, null);
    }

    @Transactional
    public void updatePlaylist(Long playlistId, String email, String newName, String newDescription, Boolean isPublic) {
        User user = getAuthenticatedUser(email);

        Playlist playlist = playlistRepository.findById(playlistId)
                .orElseThrow(() -> new BusinessException("PLAYLIST_NOT_FOUND", "Playlist não encontrada."));

        if (!playlist.getUser().getId().equals(user.getId())) {
            throw new BusinessException("UNAUTHORIZED_ACTION", "Você não tem permissão para editar esta playlist.");
        }

        if (newName != null && !newName.isBlank()) {
            playlist.setName(newName.trim());
        }

        playlist.setDescription(newDescription != null ? newDescription.trim() : null);
        if (isPublic != null) {
            playlist.setIsPublic(isPublic);
        }
        playlistRepository.save(playlist);
    }

    @Transactional
    public PlaylistResponse updatePlaylistVisibility(Long playlistId, String email, Boolean isPublic) {
        if (isPublic == null) {
            throw new BusinessException("INVALID_DATA", "Informe se a playlist é pública ou privada.");
        }
        User user = getAuthenticatedUser(email);

        Playlist playlist = playlistRepository.findById(playlistId)
                .orElseThrow(() -> new BusinessException("PLAYLIST_NOT_FOUND", "Playlist não encontrada."));

        if (!playlist.getUser().getId().equals(user.getId())) {
            throw new BusinessException("UNAUTHORIZED_ACTION",
                    "Você não tem permissão para alterar a visibilidade desta playlist.");
        }

        playlist.setIsPublic(isPublic);
        Playlist saved = playlistRepository.save(playlist);
        return playlistResponses(List.of(saved)).get(0);
    }

    @Transactional
    public PlaylistDetailsResponse createFusionPlaylist(FusionCreateRequest request, String email) {
        if (!isDuoTune()) {
            throw new BusinessException("UNAUTHORIZED_ACTION",
                    "A Playlist Fusion está disponível apenas no DuoTune.");
        }
        User user = getAuthenticatedUser(email);

        // 1. Cria a Playlist marcando como Fusion
        Playlist playlist = new Playlist();
        playlist.setUser(user);
        playlist.setName(request.name().trim());
        playlist.setIsFusion(true);
        playlist.setDescription("Fusão " + request.pattern() + "x" + request.pattern() + " gerada pelo DuoTune.");

        Playlist savedPlaylist = playlistRepository.save(playlist);

        // 2. Lógica de Intercalação (1x1, 2x2, 3x3, etc.)
        List<TrackAddRequest> list1 = request.tracksUser1();
        List<TrackAddRequest> list2 = request.tracksUser2();

        int i = 0, j = 0, position = 1;
        int pattern = request.pattern();

        java.util.Set<String> addedTrackIds = new java.util.HashSet<>();

        while (i < list1.size() || j < list2.size()) {
            for (int k = 0; k < pattern && i < list1.size(); k++) {
                position = saveFusionTrack(savedPlaylist, list1.get(i++), position, user, addedTrackIds);
            }
            for (int k = 0; k < pattern && j < list2.size(); k++) {
                position = saveFusionTrack(savedPlaylist, list2.get(j++), position, user, addedTrackIds);
            }
        }

        return getPlaylistDetails(savedPlaylist.getId(), email);
    }

    private int saveFusionTrack(Playlist playlist, TrackAddRequest req, int position, User user,
            java.util.Set<String> addedIds) {
        if (!addedIds.contains(req.trackSpotifyId())) {
            PlaylistTrack track = new PlaylistTrack();
            track.setPlaylist(playlist);
            track.setTrackSpotifyId(req.trackSpotifyId());
            track.setAddedByUser(user);
            track.setPosition(position);
            track.setTitle(req.title());
            track.setArtist(req.artist());
            track.setImageUrl(req.imageUrl());
            track.setDurationMs(savedDuration(req.trackSpotifyId()));

            playlistTrackRepository.save(track);
            addedIds.add(req.trackSpotifyId());

            return position + 1;
        }
        return position;
    }

    @Transactional(readOnly = true)
    public List<PlaylistResponse> getDuoPlaylists(String email) {
        if (!isDuoTune()) {
            throw new BusinessException("UNAUTHORIZED_ACTION",
                    "As playlists do Duo estão disponíveis apenas no DuoTune.");
        }
        User currentUser = getAuthenticatedUser(email);

        // 1. Busca o relacionamento ativo olhando para user1 e user2 simultaneamente
        Optional<Duo> activeDuoOpt = duoRepository.findActiveDuoByUserId(currentUser.getId());

        if (activeDuoOpt.isEmpty()) {
            return java.util.List.of();
        }

        Duo activeDuo = activeDuoOpt.get();

        // 2. Compara os IDs para descobrir qual deles é o amigo
        Long partnerId = activeDuo.getUser1().getId().equals(currentUser.getId())
                ? activeDuo.getUser2().getId()
                : activeDuo.getUser1().getId();

        // 3. Busca e retorna as playlists do amigo
        return playlistResponses(playlistRepository.findAllByUserIdOrderByCreatedAtDesc(partnerId));
    }

    @Transactional(readOnly = true)
    public List<PlaylistResponse> getGroupPublicPlaylists(String email) {
        User currentUser = getAuthenticatedUser(email);
        if (!isMultiTune() || multiTuneGroupRepository == null) {
            return List.of();
        }

        Optional<MultiTuneGroup> activeGroupOpt = multiTuneGroupRepository.findActiveByMemberUserId(currentUser.getId());
        if (activeGroupOpt.isEmpty()) {
            return List.of();
        }

        List<Long> otherMemberIds = activeGroupOpt.get().getMembers().stream()
                .map(member -> member.getUser().getId())
                .filter(memberId -> !memberId.equals(currentUser.getId()))
                .distinct()
                .toList();
        if (otherMemberIds.isEmpty()) {
            return List.of();
        }

        return playlistResponses(
                playlistRepository.findAllByUserIdInAndIsPublicTrueOrderByCreatedAtDesc(otherMemberIds));
    }

    private List<PlaylistResponse> playlistResponses(List<Playlist> playlists) {
        if (playlists.isEmpty()) return List.of();
        var covers = new java.util.HashMap<Long, String>();
        playlistTrackRepository.findFirstTracksByPlaylistIds(playlists.stream().map(Playlist::getId).toList())
                .forEach(track -> covers.put(track.getPlaylist().getId(), track.getImageUrl()));
        return playlists.stream()
                .map(playlist -> PlaylistResponse.fromEntity(playlist, covers.get(playlist.getId())))
                .toList();
    }
}
