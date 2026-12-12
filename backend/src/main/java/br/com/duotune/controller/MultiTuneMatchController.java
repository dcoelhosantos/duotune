package br.com.duotune.controller;

import br.com.duotune.dto.MultiTuneMatchResponse;
import br.com.duotune.service.MultiTuneMatchService;
import java.security.Principal;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProperty(name = "framework.instance", havingValue = "multitune")
@RequestMapping("/api/v1/multitune/groups/current/match")
public class MultiTuneMatchController {
    private final MultiTuneMatchService matches;

    public MultiTuneMatchController(MultiTuneMatchService matches) {
        this.matches = matches;
    }

    @GetMapping
    public MultiTuneMatchResponse.Overview overview(Principal principal) {
        return matches.overview(authenticatedEmail(principal));
    }

    @PostMapping
    public MultiTuneMatchResponse.Overview calculate(Principal principal) {
        return matches.calculate(authenticatedEmail(principal));
    }

    private String authenticatedEmail(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new InsufficientAuthenticationException("Entre na sua conta para continuar.");
        }
        return principal.getName();
    }
}
