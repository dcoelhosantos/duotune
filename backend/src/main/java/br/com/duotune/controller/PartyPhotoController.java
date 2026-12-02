package br.com.duotune.controller;

import br.com.duotune.dto.PartyPhotoDtos.AlbumDetails;
import br.com.duotune.dto.PartyPhotoDtos.AlbumSummary;
import br.com.duotune.dto.PartyPhotoDtos.PhotoInfo;
import br.com.duotune.service.PartyPhotoService;
import java.io.IOException;
import java.security.Principal;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@ConditionalOnProperty(name = "framework.instance", havingValue = "partytune")
@RequestMapping("/api/v1/parties")
public class PartyPhotoController {
    private final PartyPhotoService partyPhotos;

    public PartyPhotoController(PartyPhotoService partyPhotos) {
        this.partyPhotos = partyPhotos;
    }

    @PostMapping(value = "/guest-sessions/current/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> submit(
            @RequestHeader(name = "X-Guest-Session", required = false) String guestToken,
            @RequestParam("image") MultipartFile image) throws IOException {
        partyPhotos.submit(guestToken, image);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping("/active/photos/pending")
    public List<PhotoInfo> listPending(Principal principal) {
        return partyPhotos.listPendingForDj(authenticatedEmail(principal));
    }

    @PostMapping("/active/photos/{photoId}/accept")
    public ResponseEntity<Void> accept(Principal principal, @PathVariable Long photoId) {
        partyPhotos.accept(authenticatedEmail(principal), photoId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/active/photos/{photoId}/reject")
    public ResponseEntity<Void> reject(Principal principal, @PathVariable Long photoId) {
        partyPhotos.reject(authenticatedEmail(principal), photoId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/albums")
    public List<AlbumSummary> listAlbums(Principal principal) {
        return partyPhotos.listAlbums(authenticatedEmail(principal));
    }

    @GetMapping("/albums/{partyId}")
    public AlbumDetails getAlbum(Principal principal, @PathVariable Long partyId) {
        return partyPhotos.getAlbum(authenticatedEmail(principal), partyId);
    }

    private String authenticatedEmail(Principal principal) {
        if (principal == null) {
            throw new InsufficientAuthenticationException("Entre na sua conta para continuar.");
        }
        return principal.getName();
    }
}
