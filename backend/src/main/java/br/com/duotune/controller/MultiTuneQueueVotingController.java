package br.com.duotune.controller;

import br.com.duotune.dto.MultiTuneVotingDtos.CastTrackVoteRequest;
import br.com.duotune.dto.MultiTuneVotingDtos.CreateTrackProposalRequest;
import br.com.duotune.dto.MultiTuneVotingDtos.TrackProposalInfo;
import br.com.duotune.model.enums.TrackProposalStatus;
import br.com.duotune.service.MultiTuneQueueVotingService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProperty(name = "framework.instance", havingValue = "multitune")
@RequestMapping("/api/v1/multitune/room/proposals")
public class MultiTuneQueueVotingController {
    private final MultiTuneQueueVotingService voting;

    public MultiTuneQueueVotingController(MultiTuneQueueVotingService voting) {
        this.voting = voting;
    }

    @GetMapping
    public List<TrackProposalInfo> list(
            Principal principal,
            @RequestParam(required = false) TrackProposalStatus status) {
        return voting.list(authenticatedEmail(principal), status);
    }

    @PostMapping
    public ResponseEntity<TrackProposalInfo> propose(
            Principal principal,
            @Valid @RequestBody CreateTrackProposalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(voting.propose(authenticatedEmail(principal), request));
    }

    @PostMapping("/{proposalId}/votes")
    public TrackProposalInfo vote(
            Principal principal,
            @PathVariable Long proposalId,
            @Valid @RequestBody CastTrackVoteRequest request) {
        return voting.vote(authenticatedEmail(principal), proposalId, request);
    }

    private String authenticatedEmail(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new InsufficientAuthenticationException("Entre na sua conta para continuar.");
        }
        return principal.getName();
    }
}
