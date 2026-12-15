package br.com.duotune.exception;

import br.com.duotune.exception.dto.ErrorResponse;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {
    @Test void mapsUnreadableMultiTuneAlbumPhotosToInvalidMemoryImage() {
        String path = "/api/v1/multitune/groups/current/albums/123/photos";
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setRequestURI(path);

        var response = new GlobalExceptionHandler().image(new IOException("corrupt image"), request);

        assertEquals(400, response.getStatusCode().value());
        ErrorResponse body = (ErrorResponse) response.getBody();
        assertEquals("INVALID_MEMORY_IMAGE", body.code());
    }

    @Test void mapsTypedBusinessExceptionPreservingPublicCodeAndStatus() {
        MockHttpServletRequest duoMatch = new MockHttpServletRequest("GET", "/api/v1/duos/match");
        duoMatch.setRequestURI("/api/v1/duos/match");

        var duoResponse = new GlobalExceptionHandler().business(
                new BusinessException(ErrorType.NOT_FOUND, "Forme seu Duo para descobrir o match musical."),
                duoMatch);

        assertEquals(404, duoResponse.getStatusCode().value());
        ErrorResponse duoBody = (ErrorResponse) duoResponse.getBody();
        assertEquals("DUO_REQUIRED", duoBody.code());

        MockHttpServletRequest multiMatch = new MockHttpServletRequest("POST", "/api/v1/multitune/groups/current/match");
        multiMatch.setRequestURI("/api/v1/multitune/groups/current/match");

        var multiResponse = new GlobalExceptionHandler().business(
                new BusinessException(ErrorType.UNPROCESSABLE, "Dados insuficientes."),
                multiMatch);

        assertEquals(422, multiResponse.getStatusCode().value());
        assertEquals("INSUFFICIENT_HISTORY", ((ErrorResponse) multiResponse.getBody()).code());

        MockHttpServletRequest partyCurrent = new MockHttpServletRequest("GET", "/api/v1/partytune/parties/current");
        partyCurrent.setRequestURI("/api/v1/partytune/parties/current");

        var partyResponse = new GlobalExceptionHandler().business(
                new BusinessException(ErrorType.UNAUTHENTICATED, "Usuário não encontrado. Entre novamente."),
                partyCurrent);

        assertEquals(401, partyResponse.getStatusCode().value());
        ErrorResponse partyBody = (ErrorResponse) partyResponse.getBody();
        assertEquals("REQUEST_FAILED", partyBody.code());
        assertEquals("Usuário não encontrado. Entre novamente.", partyBody.message());
    }

    @Test void mapsCodeBasedBusinessExceptionAndTechnicalApplicationException() {
        MockHttpServletRequest partyRequest = new MockHttpServletRequest("GET", "/api/v1/partytune/parties/current");
        partyRequest.setRequestURI("/api/v1/partytune/parties/current");

        var partyResponse = new GlobalExceptionHandler().business(
                new BusinessException("PARTY_NOT_FOUND", "Festa não encontrada."),
                partyRequest);

        assertEquals(404, partyResponse.getStatusCode().value());
        assertEquals("PARTY_NOT_FOUND", ((ErrorResponse) partyResponse.getBody()).code());

        MockHttpServletRequest spotifyRequest = new MockHttpServletRequest("GET", "/api/spotify/search");
        spotifyRequest.setRequestURI("/api/spotify/search");

        var integrationResponse = new GlobalExceptionHandler().application(
                new ApplicationException(ErrorType.INTEGRATION_FAILURE, "Spotify indisponível."),
                spotifyRequest);

        assertEquals(502, integrationResponse.getStatusCode().value());
        assertEquals("SPOTIFY_REQUEST_FAILED", ((ErrorResponse) integrationResponse.getBody()).code());
    }
}
