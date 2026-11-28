package br.com.duotune.controller;

import br.com.duotune.dto.PartyGuestDtos.JoinRequest;
import br.com.duotune.dto.PartyGuestDtos.SessionInfo;
import br.com.duotune.dto.PartyGuestDtos.SessionResponse;
import br.com.duotune.service.PartyGuestSessionService;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProperty(name = "framework.instance", havingValue = "partytune")
@RequestMapping("/api/v1/parties/guest-sessions")
public class PartyGuestSessionController {
    private final PartyGuestSessionService guestSessions;

    public PartyGuestSessionController(PartyGuestSessionService guestSessions) {
        this.guestSessions = guestSessions;
    }

    @PostMapping
    public ResponseEntity<SessionResponse> join(@Valid @RequestBody JoinRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(guestSessions.join(request));
    }

    @GetMapping("/current")
    public SessionInfo current(
            @RequestHeader(name = "X-Guest-Session", required = false) String accessToken) {
        return guestSessions.current(accessToken);
    }
}
