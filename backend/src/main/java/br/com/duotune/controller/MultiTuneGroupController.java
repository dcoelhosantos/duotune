package br.com.duotune.controller;

import br.com.duotune.dto.MultiTuneGroupDtos.CreateGroupRequest;
import br.com.duotune.dto.MultiTuneGroupDtos.GroupInfo;
import br.com.duotune.dto.MultiTuneGroupDtos.GroupMemberInfo;
import br.com.duotune.dto.MultiTuneGroupDtos.InviteCodeResponse;
import br.com.duotune.dto.MultiTuneGroupDtos.JoinGroupRequest;
import br.com.duotune.service.MultiTuneGroupService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProperty(name = "framework.instance", havingValue = "multitune")
@RequestMapping("/api/v1/multitune/groups")
public class MultiTuneGroupController {
    private final MultiTuneGroupService groups;

    public MultiTuneGroupController(MultiTuneGroupService groups) {
        this.groups = groups;
    }

    @PostMapping
    public ResponseEntity<GroupInfo> create(
            Principal principal,
            @Valid @RequestBody CreateGroupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(groups.create(authenticatedEmail(principal), request));
    }

    @GetMapping("/current")
    public GroupInfo current(Principal principal) {
        return groups.current(authenticatedEmail(principal));
    }

    @PostMapping("/join")
    public GroupInfo join(
            Principal principal,
            @Valid @RequestBody JoinGroupRequest request) {
        return groups.join(authenticatedEmail(principal), request);
    }

    @PostMapping("/current/invite-code")
    public InviteCodeResponse regenerateInviteCode(Principal principal) {
        return groups.regenerateInviteCode(authenticatedEmail(principal));
    }

    @DeleteMapping("/current/members/me")
    public ResponseEntity<Void> leave(Principal principal) {
        groups.leave(authenticatedEmail(principal));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{groupId}/participants")
    public List<GroupMemberInfo> participants(Principal principal, @PathVariable Long groupId) {
        return groups.participants(authenticatedEmail(principal), groupId);
    }

    private String authenticatedEmail(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new InsufficientAuthenticationException("Entre na sua conta para continuar.");
        }
        return principal.getName();
    }
}
