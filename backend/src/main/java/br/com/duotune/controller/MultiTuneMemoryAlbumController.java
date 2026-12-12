package br.com.duotune.controller;

import br.com.duotune.dto.MultiTuneMemoryDtos.AlbumInfo;
import br.com.duotune.dto.MultiTuneMemoryDtos.CreateAlbumRequest;
import br.com.duotune.dto.MultiTuneMemoryDtos.CreatePhotoMessageRequest;
import br.com.duotune.dto.MultiTuneMemoryDtos.PhotoInfo;
import br.com.duotune.dto.MultiTuneMemoryDtos.PhotoMessageInfo;
import br.com.duotune.service.MultiTuneMemoryAlbumService;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@ConditionalOnProperty(name = "framework.instance", havingValue = "multitune")
@RequestMapping("/api/v1/multitune/groups/current/albums")
public class MultiTuneMemoryAlbumController {
    private final MultiTuneMemoryAlbumService albums;

    public MultiTuneMemoryAlbumController(MultiTuneMemoryAlbumService albums) {
        this.albums = albums;
    }

    @GetMapping
    public List<AlbumInfo> listAlbums(Principal principal) {
        return albums.listAlbums(authenticatedEmail(principal));
    }

    @PostMapping
    public ResponseEntity<AlbumInfo> createAlbum(
            Principal principal, @Valid @RequestBody CreateAlbumRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(albums.createAlbum(authenticatedEmail(principal), request));
    }

    @GetMapping("/{albumId}/photos")
    public List<PhotoInfo> listPhotos(Principal principal, @PathVariable Long albumId) {
        return albums.listPhotos(authenticatedEmail(principal), albumId);
    }

    @PostMapping(value = "/{albumId}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PhotoInfo> addPhoto(
            Principal principal, @PathVariable Long albumId, @RequestParam("image") MultipartFile image)
            throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(albums.addPhoto(authenticatedEmail(principal), albumId, image));
    }

    @GetMapping("/{albumId}/photos/{photoId}/messages")
    public List<PhotoMessageInfo> listMessages(
            Principal principal, @PathVariable Long albumId, @PathVariable Long photoId) {
        return albums.listMessages(authenticatedEmail(principal), albumId, photoId);
    }

    @PostMapping("/{albumId}/photos/{photoId}/messages")
    public ResponseEntity<PhotoMessageInfo> addMessage(
            Principal principal,
            @PathVariable Long albumId,
            @PathVariable Long photoId,
            @Valid @RequestBody CreatePhotoMessageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                albums.addMessage(authenticatedEmail(principal), albumId, photoId, request));
    }

    private String authenticatedEmail(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new InsufficientAuthenticationException("Entre na sua conta para continuar.");
        }
        return principal.getName();
    }
}
