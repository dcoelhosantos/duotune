package br.com.duotune.controller;

import br.com.duotune.dto.PartyRoomDtos.CloseRoomRequest;
import br.com.duotune.dto.PartyRoomDtos.CloseRoomResponse;
import br.com.duotune.dto.PartyRoomDtos.RoomInfo;
import br.com.duotune.service.PartyRoomService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProperty(name = "framework.instance", havingValue = "partytune")
@RequestMapping("/api/v1/parties")
public class PartyRoomController {
    private final PartyRoomService parties;

    public PartyRoomController(PartyRoomService parties) {
        this.parties = parties;
    }

    @PostMapping
    public ResponseEntity<RoomInfo> create(Principal principal) {
        String email = authenticatedEmail(principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(parties.create(email));
    }

    @GetMapping("/active")
    public RoomInfo current(Principal principal) {
        return parties.current(authenticatedEmail(principal));
    }

    @DeleteMapping("/active")
    public ResponseEntity<CloseRoomResponse> close(
            Principal principal,
            @Valid @RequestBody(required = false) CloseRoomRequest request) {
        return ResponseEntity.ok(parties.close(authenticatedEmail(principal), request));
    }

    private String authenticatedEmail(Principal principal) {
        if (principal == null) {
            throw new InsufficientAuthenticationException("Entre na sua conta para continuar.");
        }
        return principal.getName();
    }
}
