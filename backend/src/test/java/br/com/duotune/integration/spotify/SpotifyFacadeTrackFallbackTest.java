package br.com.duotune.integration.spotify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;

import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.model.User;
import br.com.duotune.port.music.TrackCatalog;
import br.com.duotune.repository.TrackMetadataRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.response.MockRestResponseCreators;
import org.springframework.web.client.RestTemplate;

class SpotifyFacadeTrackFallbackTest {
    private static final String TRACK_ID = "4u7EnebtmKWzUH433cf5Qv";

    @Test
    void facadeUsesPersonalCatalogWhenUserHasSpotifyConnected() {
        SpotifyOAuthService oauth = mock(SpotifyOAuthService.class);
        SpotifyService search = mock(SpotifyService.class);
        SpotifyRoomCatalog catalog = mock(SpotifyRoomCatalog.class);
        SpotifyHistoryService history = mock(SpotifyHistoryService.class);

        User connected = new User();
        connected.setEmail("dj@mail.com");
        connected.setSpotifyRefreshToken("refresh-token");
        TrackCatalog.Track expected = new TrackCatalog.Track(TRACK_ID, "Bohemian Rhapsody", "Queen", "https://img/1", 354000L);

        when(oauth.user("dj@mail.com")).thenReturn(connected);
        when(catalog.track("dj@mail.com", TRACK_ID)).thenReturn(expected);

        SpotifyFacade facade = new SpotifyFacade(oauth, search, catalog, history);
        assertEquals(expected, facade.track("dj@mail.com", TRACK_ID));
        verify(catalog).track("dj@mail.com", TRACK_ID);
        verify(search, never()).getWithAppToken("tracks/" + TRACK_ID);
    }

    @Test
    void facadeFallsBackToClientCredentialsWhenUserHasNoSpotifyConnected() {
        SpotifyOAuthService oauth = mock(SpotifyOAuthService.class);
        SpotifyHistoryService history = mock(SpotifyHistoryService.class);
        TrackMetadataRepository metadata = mock(TrackMetadataRepository.class);
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

        User disconnected = new User();
        disconnected.setEmail("member@mail.com");
        disconnected.setSpotifyRefreshToken(null);
        when(oauth.user("member@mail.com")).thenReturn(disconnected);

        server.expect(requestTo("https://accounts.spotify.com/api/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(MockRestResponseCreators.withSuccess(
                        "{\"access_token\":\"app-token\",\"expires_in\":3600}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.spotify.com/v1/tracks/" + TRACK_ID + "?market=BR"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer app-token"))
                .andRespond(MockRestResponseCreators.withSuccess(
                        """
                        {
                          "id": "4u7EnebtmKWzUH433cf5Qv",
                          "name": "Bohemian Rhapsody",
                          "is_playable": true,
                          "duration_ms": 354320,
                          "artists": [{"name": "Queen"}],
                          "album": {"images": [{"url": "https://img.example/queen.jpg"}]}
                        }
                        """,
                        MediaType.APPLICATION_JSON));

        SpotifyService search = new SpotifyService(metadata, "cid", "csecret", restTemplate);
        SpotifyRoomCatalog catalog = new SpotifyRoomCatalog(oauth, new RestTemplate());
        SpotifyFacade facade = new SpotifyFacade(oauth, search, catalog, history);

        TrackCatalog.Track track = facade.track("member@mail.com", TRACK_ID);

        assertEquals(TRACK_ID, track.id());
        assertEquals("Bohemian Rhapsody", track.title());
        assertEquals("Queen", track.artist());
        assertEquals("https://img.example/queen.jpg", track.imageUrl());
        assertEquals(354320L, track.durationMs());
        server.verify();
    }

    @Test
    void facadeFallbackRejectsInvalidIdUnplayableTrackAndNotFound() {
        SpotifyOAuthService oauth = mock(SpotifyOAuthService.class);
        SpotifyHistoryService history = mock(SpotifyHistoryService.class);
        TrackMetadataRepository metadata = mock(TrackMetadataRepository.class);
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

        User disconnected = new User();
        disconnected.setEmail("member@mail.com");
        when(oauth.user("member@mail.com")).thenReturn(disconnected);

        server.expect(requestTo("https://accounts.spotify.com/api/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(MockRestResponseCreators.withSuccess(
                        "{\"access_token\":\"app-token\",\"expires_in\":3600}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.spotify.com/v1/tracks/" + TRACK_ID + "?market=US"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(MockRestResponseCreators.withSuccess(
                        "{\"id\":\"4u7EnebtmKWzUH433cf5Qv\",\"name\":\"Blocked\",\"is_playable\":false,\"duration_ms\":200000}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.spotify.com/v1/tracks/1111111111111111111111?market=US"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(MockRestResponseCreators.withResourceNotFound());

        SpotifyService search = new SpotifyService(metadata, "cid", "csecret", "us", restTemplate);
        SpotifyRoomCatalog catalog = new SpotifyRoomCatalog(oauth, new RestTemplate());
        SpotifyFacade facade = new SpotifyFacade(oauth, search, catalog, history);

        ApplicationException invalid = assertThrows(ApplicationException.class,
                () -> facade.track("member@mail.com", "../me"));
        assertEquals(ErrorType.INVALID_INPUT, invalid.getType());

        ApplicationException unplayable = assertThrows(ApplicationException.class,
                () -> facade.track("member@mail.com", TRACK_ID));
        assertEquals(ErrorType.CONFLICT, unplayable.getType());

        ApplicationException notFound = assertThrows(ApplicationException.class,
                () -> facade.track("member@mail.com", "1111111111111111111111"));
        assertEquals(ErrorType.NOT_FOUND, notFound.getType());

        server.verify();
    }
}
