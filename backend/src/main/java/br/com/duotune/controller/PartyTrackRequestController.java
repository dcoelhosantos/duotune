package br.com.duotune.controller;

import br.com.duotune.dto.PartyTrackRequestDtos.CreateTrackRequest;
import br.com.duotune.dto.PartyTrackRequestDtos.GuestRoomView;
import br.com.duotune.dto.PartyTrackRequestDtos.TrackRequestInfo;
import br.com.duotune.dto.TrackResponseDTO;
import br.com.duotune.model.enums.PartyTrackRequestStatus;
import br.com.duotune.service.PartyTrackRequestService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProperty(name = "framework.instance", havingValue = "partytune")
@RequestMapping("/api/v1/parties")
public class PartyTrackRequestController {
    private static final String GUEST_SESSION_HEADER = "X-Guest-Session";

    private final PartyTrackRequestService trackRequests;

    public PartyTrackRequestController(PartyTrackRequestService trackRequests) {
        this.trackRequests = trackRequests;
    }

    @GetMapping("/guest-sessions/current/tracks/search")
    public List<TrackResponseDTO> searchTracksForGuest(
            @RequestHeader(name = GUEST_SESSION_HEADER, required = false) String accessToken,
            @RequestParam String q) {
        return trackRequests.searchTracksForGuest(accessToken, q);
    }

    @GetMapping("/guest-sessions/current/room")
    public GuestRoomView guestRoom(
            @RequestHeader(name = GUEST_SESSION_HEADER, required = false) String accessToken) {
        return trackRequests.guestRoomView(accessToken);
    }

    @PostMapping("/guest-sessions/current/requests")
    public ResponseEntity<TrackRequestInfo> submit(
            @RequestHeader(name = GUEST_SESSION_HEADER, required = false) String accessToken,
            @Valid @RequestBody CreateTrackRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(trackRequests.submit(accessToken, request));
    }

    @GetMapping("/guest-sessions/current/requests")
    public List<TrackRequestInfo> listForGuest(
            @RequestHeader(name = GUEST_SESSION_HEADER, required = false) String accessToken) {
        return trackRequests.listForGuest(accessToken);
    }

    @GetMapping("/active/requests")
    public List<TrackRequestInfo> listForDj(
            Principal principal,
            @RequestParam(required = false) PartyTrackRequestStatus status) {
        return trackRequests.listForDj(authenticatedEmail(principal), status);
    }

    @PostMapping("/active/requests/{requestId}/accept")
    public TrackRequestInfo accept(Principal principal, @PathVariable Long requestId) {
        return trackRequests.accept(authenticatedEmail(principal), requestId);
    }

    @PostMapping("/active/requests/{requestId}/reject")
    public TrackRequestInfo reject(Principal principal, @PathVariable Long requestId) {
        return trackRequests.reject(authenticatedEmail(principal), requestId);
    }

    private String authenticatedEmail(Principal principal) {
        if (principal == null) {
            throw new InsufficientAuthenticationException("Entre na sua conta para continuar.");
        }
        return principal.getName();
    }
}