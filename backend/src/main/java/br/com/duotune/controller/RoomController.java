package br.com.duotune.controller;

import br.com.duotune.service.RoomService;
import br.com.duotune.dto.RoomDtos.*;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

@RestController
@RequestMapping("/api/v1/rooms/current")
public class RoomController {
    private final RoomService rooms;
    public RoomController(RoomService rooms) { this.rooms = rooms; }

    @GetMapping
    public RoomInfo current(Principal principal) { return rooms.current(authenticatedEmail(principal)); }

    @PostMapping("/messages")
    public State chat(Principal principal, @RequestBody ChatRequest request) {
        return rooms.chat(authenticatedEmail(principal), request);
    }

    @PostMapping("/queue")
    public State addTrack(Principal principal, @RequestBody AddTrackRequest request) {
        return rooms.addTrack(authenticatedEmail(principal), request);
    }

    @PostMapping("/queue/playlists/{playlistId}")
    public State addPlaylist(Principal principal, @PathVariable Long playlistId,
                                         @RequestBody(required = false) AddPlaylistRequest request) {
        return rooms.addPlaylist(authenticatedEmail(principal), playlistId, request);
    }

    @DeleteMapping("/queue/{entryId}")
    public State removeTrack(Principal principal, @PathVariable String entryId) {
        return rooms.removeTrack(authenticatedEmail(principal), entryId);
    }

    @PostMapping("/playback")
    public State playback(Principal principal, @RequestBody PlaybackRequest request) {
        return rooms.playback(authenticatedEmail(principal), request);
    }

    @PostMapping("/ready")
    public State readiness(Principal principal, @RequestBody ReadyRequest request) {
        return rooms.readiness(authenticatedEmail(principal), request);
    }

    private String authenticatedEmail(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new InsufficientAuthenticationException("Entre na sua conta para continuar.");
        }
        return principal.getName();
    }
}