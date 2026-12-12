package br.com.duotune.dto;

import jakarta.validation.constraints.Size;

public record PlaylistUpdateRequest(
        @Size(max = 100, message = "O nome da playlist deve ter no máximo 100 caracteres.") String name,
        @Size(max = 500, message = "A descrição deve ter no máximo 500 caracteres.") String description,
        Boolean isPublic) {
}
