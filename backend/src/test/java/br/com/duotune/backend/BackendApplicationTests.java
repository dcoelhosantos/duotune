package br.com.duotune.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
	"JWT_SECRET=test-jwt-secret-key",
	"MAIL_PASSWORD=test-mail-password",
	"SPOTIFY_CLIENT_ID=test-spotify-client-id",
	"SPOTIFY_CLIENT_SECRET=test-spotify-client-secret"
})
class BackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
