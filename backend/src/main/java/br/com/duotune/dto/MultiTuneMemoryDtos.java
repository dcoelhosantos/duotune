package br.com.duotune.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class MultiTuneMemoryDtos {
    private MultiTuneMemoryDtos() {}

    public record CreateAlbumRequest(
            @NotBlank(message = "Informe o nome do álbum.")
            @Size(min = 2, max = 100, message = "O nome do álbum deve ter entre 2 e 100 caracteres.")
            String name) {}

    public record CreatePhotoMessageRequest(
            @NotBlank(message = "Escreva uma mensagem.")
            @Size(max = 1000, message = "A mensagem deve ter no máximo 1000 caracteres.")
            String content) {}

    public record AlbumInfo(
            Long id,
            Long groupId,
            String name,
            Long createdByUserId,
            String createdByName,
            Instant createdAt) {}

    public record PhotoInfo(
            Long id,
            Long albumId,
            String imageData,
            Long uploadedByUserId,
            String uploadedByName,
            Instant createdAt) {}

    public record PhotoMessageInfo(
            Long id,
            Long photoId,
            String content,
            Long authorUserId,
            String authorName,
            Instant createdAt) {}
}
