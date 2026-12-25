package app.alice.common.internal;

import app.alice.BackendTest;
import app.alice.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.multipart.MultipartResolver;

import static org.assertj.core.api.Assertions.assertThat;

@BackendTest
class OddRequestsTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    ApplicationContext context;

    @Autowired
    JdbcClient service;

    /** Without this limit, one stranger could fill the memory. The largest request of the web app has about 12,000 bytes. */
    @Test
    void aVeryLongBodyIsRefused() {
        assertThat(mvc.post().uri("/api/auth/code").with(TestUsers.signedIn(TestUsers.create(service)))
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\": \"a\"" + " ".repeat(60_000) + "}"))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().doesNotHavePath("$.code");
    }

    /** The limit above is for JSON. YAML would go around it, and long YAML takes minutes to read. */
    @Test
    void yamlIsNeitherReadNorWritten() {
        assertThat(mvc.post().uri("/api/auth/code").with(TestUsers.signedIn(TestUsers.create(service)))
                .contentType(MediaType.APPLICATION_YAML).content("email: someone@example.com"))
                .hasStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(mvc.get().uri("/api/auth/session").accept(MediaType.APPLICATION_YAML)).hasStatus(HttpStatus.NOT_ACCEPTABLE);
    }

    /** With a resolver, Spring reads uploads for every address, and a broken one ends in a server error. */
    @Test
    void uploadsAreOff() {
        assertThat(context.getBeansOfType(MultipartResolver.class)).isEmpty();
    }
}
