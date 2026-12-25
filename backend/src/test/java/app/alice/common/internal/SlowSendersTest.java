package app.alice.common.internal;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.tomcat.autoconfigure.servlet.TomcatServletWebServerAutoConfiguration;
import org.springframework.boot.web.server.servlet.context.AnnotationConfigServletWebServerApplicationContext;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;

/** The web server with the settings in {@code application.yaml}, and nothing else of the application. */
class SlowSendersTest {

    private static final int SENDERS = 5;

    /** By default, 200 requests that never finish would use up all threads, and nobody else would get an answer. */
    @Test
    void requestsThatNeverFinishDoNotKeepOthersWaiting() {
        new WebApplicationContextRunner(AnnotationConfigServletWebServerApplicationContext::new)
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withConfiguration(AutoConfigurations.of(TomcatServletWebServerAutoConfiguration.class,
                        DispatcherServletAutoConfiguration.class, WebMvcAutoConfiguration.class))
                .withBean(Endpoints.class)
                .withPropertyValues("server.port=0", "server.tomcat.threads.max=" + SENDERS, "server.tomcat.threads.min-spare=1")
                .run(context -> {
                    int port = context.getSourceApplicationContext(AnnotationConfigServletWebServerApplicationContext.class)
                            .getWebServer().getPort();
                    List<Socket> senders = new ArrayList<>();
                    try {
                        for (int i = 0; i < SENDERS; i++) {
                            senders.add(sendOneByteOfTen(port));
                        }
                        assertThat(context.getBean(Endpoints.class).reading.await(10, TimeUnit.SECONDS)).isTrue();

                        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/quick"))
                                .timeout(Duration.ofSeconds(5)).build();
                        assertThat(HttpClient.newHttpClient().send(request, BodyHandlers.ofString()).body()).isEqualTo("here");
                    } finally {
                        for (Socket sender : senders) {
                            sender.close();
                        }
                    }
                });
    }

    private static Socket sendOneByteOfTen(int port) throws IOException {
        Socket socket = new Socket(InetAddress.getLoopbackAddress(), port);
        socket.getOutputStream().write("POST /slow HTTP/1.1\r\nHost: localhost\r\nContent-Length: 10\r\n\r\nx"
                .getBytes(StandardCharsets.US_ASCII));
        return socket;
    }

    @RestController
    static class Endpoints {

        private final CountDownLatch reading = new CountDownLatch(SENDERS);

        @GetMapping("/quick")
        String quick() {
            return "here";
        }

        @PostMapping("/slow")
        void slow(HttpServletRequest request) throws IOException {
            reading.countDown();
            request.getInputStream().readAllBytes();
        }
    }
}
