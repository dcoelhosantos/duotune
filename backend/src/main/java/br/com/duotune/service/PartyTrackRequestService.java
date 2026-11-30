package br.com.duotune.service;

import br.com.duotune.dto.PartyGuestDtos.SessionInfo;
import br.com.duotune.dto.PartyTrackRequestDtos.CreateTrackRequest;
import br.com.duotune.dto.PartyTrackRequestDtos.GuestRoomView;
import br.com.duotune.dto.PartyTrackRequestDtos.TrackRequestInfo;
import br.com.duotune.dto.RoomDtos.State;
import br.com.duotune.dto.TrackResponseDTO;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.framework.policy.ParticipantLinkPolicy;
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
import java.util.Objects;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "framework.instance", havingValue = "partytune")
public class PartyTrackRequestService {
    private static final String SPOTIFY_TRACK_ID_PATTERN = "[A-Za-z0-9]{22}";

    private final PartyTrackRequestRepository requests;
    private final PartyRoomRepository parties;
    private final UserRepository users;
    private final PartyGuestSessionService guestSessions;
    private final TrackSearch trackSearch;
    private final TrackCatalog trackCatalog;
    private final RoomService roomService;
    private final ParticipantLinkPolicy participantLinks;

    public PartyTrackRequestService(
            PartyTrackRequestRepository requests,
            PartyRoomRepository parties,
            UserRepository users,
            PartyGuestSessionService guestSessions,
            TrackSearch trackSearch,
            TrackCatalog trackCatalog,
            RoomService roomService,
            ParticipantLinkPolicy participantLinks) {
        this.requests = requests;
        this.parties = parties;
        this.users = users;
        this.guestSessions = guestSessions;
        this.trackSearch = trackSearch;
        this.trackCatalog = trackCatalog;
        this.roomService = roomService;
        this.participantLinks = participantLinks;
    }

    public List<TrackResponseDTO> searchTracksForGuest(String guestToken, String query) {
        guestSessions.current(guestToken);
        if (query == null || query.isBlank()) {
            throw new BusinessException("INVALID_DATA", "Informe o nome da música ou artista para buscar.");
        }
        return trackSearch.searchTracks(query.trim());
    }

    @Transactional(readOnly = true)
    public GuestRoomView guestRoomView(String guestToken) {
        SessionInfo session = guestSessions.current(guestToken);
        PartyRoom party = activePartyById(session.partyId());
        ParticipantGroup group = participantLinks.findActiveGroupFor(party.getDj().getId())
                .filter(activeGroup -> Objects.equals(activeGroup.id(), party.getId()))
                .orElseThrow(() -> new BusinessException("GUEST_SESSION_EXPIRED",
                        "O DJ encerrou a festa e sua sessão foi finalizada."));

        State state = roomService.roomStateForParty(group);
        TrackCatalog.Track currentTrack = state.queue().isEmpty() ? null : state.queue().get(0).track();
        long positionMs = currentPositionMs(state, currentTrack);
        return new GuestRoomView(party.getId(), party.getJoinCode(), state.playback().playing(),
                positionMs, currentTrack, state.queue());
    }

    @Transactional
    public TrackRequestInfo submit(String guestToken, CreateTrackRequest payload) {
        SessionInfo session = guestSessions.current(guestToken);
        PartyRoom party = activePartyById(session.partyId());

        String trackId = payload.trackId().trim();
        if (!trackId.matches(SPOTIFY_TRACK_ID_PATTERN)) {
            throw new BusinessException("INVALID_DATA", "Música inválida.");
        }

        if (requests.existsByPartyRoom_IdAndTrackIdAndStatus(
                party.getId(), trackId, PartyTrackRequestStatus.PENDING)) {
            throw new BusinessException("TRACK_REQUEST_ALREADY_PENDING",
                    "Essa música já foi sugerida e aguarda aprovação do DJ.");
        }

        TrackCatalog.Track canonicalTrack = trackCatalog.track(party.getDj().getEmail(), trackId);
        PartyTrackRequest created = new PartyTrackRequest(
                party, session.guestId(), session.displayName(),
                canonicalTrack.id(), canonicalTrack.title(), canonicalTrack.artist(),
                canonicalTrack.imageUrl(), canonicalTrack.durationMs());
        return info(requests.save(created));
    }

    @Transactional(readOnly = true)
    public List<TrackRequestInfo> listForGuest(String guestToken) {
        SessionInfo session = guestSessions.current(guestToken);
        return requests.findByPartyRoom_IdAndGuestIdOrderByRequestedAtDesc(
                        session.partyId(), session.guestId()).stream()
                .map(this::info)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TrackRequestInfo> listForDj(String djEmail, PartyTrackRequestStatus status) {
        User dj = user(djEmail);
        PartyRoom party = parties.findByDj_IdAndActiveTrue(dj.getId())
                .orElseThrow(() -> new BusinessException("PARTY_NOT_FOUND", "Você não possui uma festa ativa."));
        List<PartyTrackRequest> items = status == null
                ? requests.findByPartyRoom_IdOrderByRequestedAtAsc(party.getId())
                : requests.findByPartyRoom_IdAndStatusOrderByRequestedAtAsc(party.getId(), status);
        return items.stream().map(this::info).toList();
    }

    @Transactional
    public TrackRequestInfo accept(String djEmail, Long requestId) {
        User dj = user(djEmail);
        PartyTrackRequest request = requirePendingRequestForDj(dj, requestId);

        TrackCatalog.Track track = resolveCanonicalTrack(djEmail, request);
        Instant moderatedAt = Instant.now();
        int updated = requests.transitionStatus(
                request.getId(), PartyTrackRequestStatus.PENDING, PartyTrackRequestStatus.ACCEPTED, moderatedAt);
        if (updated != 1) {
            throw new BusinessException("TRACK_REQUEST_ALREADY_MODERATED", "Este pedido já foi moderado.");
        }

        roomService.enqueueApprovedTrack(djEmail, request.getPartyRoom().getId(), track);
        return info(request, track, PartyTrackRequestStatus.ACCEPTED, moderatedAt);
    }

    @Transactional
    public TrackRequestInfo reject(String djEmail, Long requestId) {
        User dj = user(djEmail);
        PartyTrackRequest request = requirePendingRequestForDj(dj, requestId);

        Instant moderatedAt = Instant.now();
        int updated = requests.transitionStatus(
                request.getId(), PartyTrackRequestStatus.PENDING, PartyTrackRequestStatus.REJECTED, moderatedAt);
        if (updated != 1) {
            throw new BusinessException("TRACK_REQUEST_ALREADY_MODERATED", "Este pedido já foi moderado.");
        }
        return info(request, PartyTrackRequestStatus.REJECTED, moderatedAt);
    }

    private PartyTrackRequest requirePendingRequestForDj(User dj, Long requestId) {
        PartyTrackRequest request = requests.findByIdForUpdate(requestId)
                .orElseThrow(() -> new BusinessException("TRACK_REQUEST_NOT_FOUND",
                        "Pedido de música não encontrado."));

        PartyRoom party = request.getPartyRoom();
        if (!Objects.equals(party.getDj().getId(), dj.getId())) {
            throw new BusinessException("UNAUTHORIZED_ACTION",
                    "Somente o DJ da festa pode moderar pedidos desta sala.");
        }
        if (!party.isActive()) {
            throw new BusinessException("PARTY_CLOSED", "Esta festa já foi encerrada.");
        }
        if (request.getStatus() != PartyTrackRequestStatus.PENDING) {
            throw new BusinessException("TRACK_REQUEST_ALREADY_MODERATED",
                    "Este pedido já foi moderado.");
        }
        return request;
    }

    private TrackCatalog.Track resolveCanonicalTrack(String djEmail, PartyTrackRequest request) {
        Long duration = request.getDurationMs();
        if (duration != null && duration > 0
                && request.getTitle() != null && !request.getTitle().isBlank()
                && request.getArtist() != null && !request.getArtist().isBlank()) {
            return new TrackCatalog.Track(
                    request.getTrackId(), request.getTitle(), request.getArtist(),
                    request.getImageUrl(), duration);
        }
        return trackCatalog.track(djEmail, request.getTrackId());
    }

    private PartyRoom activePartyById(Long partyId) {
        PartyRoom party = parties.findById(partyId).orElse(null);
        if (party == null || !party.isActive()) {
            throw new BusinessException("GUEST_SESSION_EXPIRED",
                    "O DJ encerrou a festa e sua sessão foi finalizada.");
        }
        return party;
    }

    private User user(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ApplicationException(ErrorType.UNAUTHENTICATED,
                        "Usuário não encontrado. Entre novamente."));
    }

    private long currentPositionMs(State state, TrackCatalog.Track currentTrack) {
        if (currentTrack == null) return 0;
        long elapsed = state.playback().playing()
                ? Math.max(0, state.serverTime() - state.playback().updatedAt())
                : 0;
        return Math.min(currentTrack.durationMs(), state.playback().positionMs() + elapsed);
    }

    private TrackRequestInfo info(PartyTrackRequest request) {
        return info(request, request.getStatus(), request.getModeratedAt());
    }

    private TrackRequestInfo info(PartyTrackRequest request, PartyTrackRequestStatus status, Instant moderatedAt) {
        return new TrackRequestInfo(
                request.getId(),
                request.getPartyRoom().getId(),
                request.getGuestId(),
                request.getGuestName(),
                request.getTrackId(),
                request.getTitle(),
                request.getArtist(),
                request.getImageUrl(),
                request.getDurationMs(),
                status,
                request.getRequestedAt(),
                moderatedAt);
    }

    private TrackRequestInfo info(PartyTrackRequest request, TrackCatalog.Track track,
                                  PartyTrackRequestStatus status, Instant moderatedAt) {
        return new TrackRequestInfo(
                request.getId(),
                request.getPartyRoom().getId(),
                request.getGuestId(),
                request.getGuestName(),
                track.id(),
                track.title(),
                track.artist(),
                track.imageUrl(),
                track.durationMs(),
                status,
                request.getRequestedAt(),
                moderatedAt);
    }
}