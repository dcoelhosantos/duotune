package br.com.duotune.service;

import br.com.duotune.dto.PartyRoomDtos.CloseRoomRequest;
import br.com.duotune.dto.PartyRoomDtos.CloseRoomResponse;
import br.com.duotune.dto.PartyRoomDtos.RoomInfo;
import br.com.duotune.dto.PlaylistResponse;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.framework.model.ExperienceRecordType;
import br.com.duotune.framework.policy.ExperienceRecordingPolicy;
import br.com.duotune.model.PartyRoom;
import br.com.duotune.model.PartyRoomPlayedTrack;
import br.com.duotune.model.Playlist;
import br.com.duotune.model.PlaylistTrack;
import br.com.duotune.model.User;
import br.com.duotune.repository.PartyRoomPlayedTrackRepository;
import br.com.duotune.repository.PartyRoomRepository;
import br.com.duotune.repository.PlaylistRepository;
import br.com.duotune.repository.PlaylistTrackRepository;
import br.com.duotune.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "framework.instance", havingValue = "partytune")
public class PartyRoomService {
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter PLAYLIST_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final UserRepository users;
    private final PartyRoomRepository parties;
    private final PartyRoomPlayedTrackRepository playedTracks;
    private final PlaylistRepository playlists;
    private final PlaylistTrackRepository playlistTracks;
    private final PartyGuestSessionService guestSessions;
    private final RoomService rooms;
    private final ExperienceRecordingPolicy recordingPolicy;
    private final PartyPhotoService partyPhotos;

    @Autowired
    public PartyRoomService(UserRepository users, PartyRoomRepository parties,
            PartyRoomPlayedTrackRepository playedTracks, PlaylistRepository playlists,
            PlaylistTrackRepository playlistTracks, PartyGuestSessionService guestSessions,
            RoomService rooms, ExperienceRecordingPolicy recordingPolicy, PartyPhotoService partyPhotos) {
        this.users = users;
        this.parties = parties;
        this.playedTracks = playedTracks;
        this.playlists = playlists;
        this.playlistTracks = playlistTracks;
        this.guestSessions = guestSessions;
        this.rooms = rooms;
        this.recordingPolicy = recordingPolicy;
        this.partyPhotos = partyPhotos;
    }

    public PartyRoomService(UserRepository users, PartyRoomRepository parties,
            PartyRoomPlayedTrackRepository playedTracks, PlaylistRepository playlists,
            PlaylistTrackRepository playlistTracks, PartyGuestSessionService guestSessions,
            RoomService rooms, ExperienceRecordingPolicy recordingPolicy) {
        this(users, parties, playedTracks, playlists, playlistTracks, guestSessions,
                rooms, recordingPolicy, null);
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
        return info(parties.save(party), 0);
    }

    @Transactional(readOnly = true)
    public RoomInfo current(String email) {
        User dj = user(email);
        PartyRoom party = parties.findByDj_IdAndActiveTrue(dj.getId())
                .orElseThrow(() -> new BusinessException("PARTY_NOT_FOUND", "Você não possui uma festa ativa."));
        int playedCount = playedTracks.countByPartyRoom_Id(party.getId());
        return info(party, playedCount);
    }

    @Transactional
    public CloseRoomResponse close(String email) {
        return close(email, null);
    }

    @Transactional
    public CloseRoomResponse close(String email, CloseRoomRequest request) {
        User dj = user(email);
        users.lockParticipants(List.of(dj.getId()));
        PartyRoom party = parties.findByDj_IdAndActiveTrue(dj.getId())
                .orElseThrow(() -> new BusinessException("PARTY_NOT_FOUND", "Você não possui uma festa ativa."));

        rooms.closePartyRoom(party.getId());
        party.close();
        guestSessions.revokeForParty(party.getId());
        int approvedPhotosCount = partyPhotos == null ? 0 : partyPhotos.archiveOnPartyClose(party.getId());

        List<PartyRoomPlayedTrack> uniquePlayed = deduplicateByTrackId(
                playedTracks.findAllByPartyRoom_IdOrderByPositionAsc(party.getId()));

        PlaylistResponse finalPlaylist = null;
        if (recordingPolicy.supports(ExperienceRecordType.FINAL_QUEUE_PLAYLIST) && !uniquePlayed.isEmpty()) {
            finalPlaylist = saveFinalPlaylist(party, dj, uniquePlayed, request);
            party.setFinalPlaylistId(finalPlaylist.id());
        }

        PartyRoom savedParty = parties.save(party);
        return new CloseRoomResponse(info(savedParty, uniquePlayed.size()), finalPlaylist,
                uniquePlayed.size(), approvedPhotosCount);
    }

    private PlaylistResponse saveFinalPlaylist(PartyRoom party, User dj,
            List<PartyRoomPlayedTrack> uniquePlayed, CloseRoomRequest request) {
        String resolvedName = resolvePlaylistName(party, request);

        Playlist playlist = new Playlist();
        playlist.setUser(dj);
        playlist.setName(resolvedName);
        playlist.setIsFusion(false);
        String partyDate = PLAYLIST_DATE_FORMAT.format(party.getStartedAt().atZone(DEFAULT_ZONE));
        playlist.setDescription("Playlist salva automaticamente com as músicas tocadas na festa "
                + "em " + partyDate + ".");
        Playlist savedPlaylist = playlists.save(playlist);

        List<PlaylistTrack> items = new ArrayList<>(uniquePlayed.size());
        String coverImageUrl = null;
        int position = 1;
        for (PartyRoomPlayedTrack played : uniquePlayed) {
            PlaylistTrack track = new PlaylistTrack();
            track.setPlaylist(savedPlaylist);
            track.setTrackSpotifyId(played.getTrackId());
            track.setAddedByUser(dj);
            track.setPosition(position++);
            track.setTitle(played.getTitle());
            track.setArtist(played.getArtist());
            track.setImageUrl(played.getImageUrl());
            track.setDurationMs(played.getDurationMs());
            items.add(track);
            if (coverImageUrl == null && played.getImageUrl() != null && !played.getImageUrl().isBlank()) {
                coverImageUrl = played.getImageUrl();
            }
        }
        playlistTracks.saveAll(items);
        return PlaylistResponse.fromEntity(savedPlaylist, coverImageUrl);
    }

    private List<PartyRoomPlayedTrack> deduplicateByTrackId(List<PartyRoomPlayedTrack> tracks) {
        Map<String, PartyRoomPlayedTrack> unique = new LinkedHashMap<>();
        for (PartyRoomPlayedTrack track : tracks) {
            if (track.getTrackId() != null && !track.getTrackId().isBlank()) {
                unique.putIfAbsent(track.getTrackId(), track);
            }
        }
        return List.copyOf(unique.values());
    }

    private String resolvePlaylistName(PartyRoom party, CloseRoomRequest request) {
        if (request != null && request.playlistName() != null && !request.playlistName().isBlank()) {
            String trimmed = request.playlistName().trim();
            return trimmed.length() > 100 ? trimmed.substring(0, 100) : trimmed;
        }
        Instant reference = party.getClosedAt() != null ? party.getClosedAt() : Instant.now();
        String formattedDate = PLAYLIST_DATE_FORMAT.format(reference.atZone(DEFAULT_ZONE));
        return "Festa " + party.getJoinCode() + " · " + formattedDate;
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

    private RoomInfo info(PartyRoom party, int playedTracksCount) {
        return new RoomInfo(party.getId(), party.getJoinCode(), party.isActive(),
                party.getStartedAt(), party.getClosedAt(), party.getFinalPlaylistId(), playedTracksCount);
    }
}
