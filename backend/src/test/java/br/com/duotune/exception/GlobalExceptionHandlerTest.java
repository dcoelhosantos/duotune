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
}
