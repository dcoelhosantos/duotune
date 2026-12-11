package br.com.duotune.dto;

import jakarta.validation.constraints.NotNull;

public record PlaylistVisibilityRequest(
        @NotNull(message = "Informe se a playlist é pública ou privada.") Boolean isPublic) {
}
