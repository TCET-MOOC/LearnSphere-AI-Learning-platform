package com.MOOC.OnlineLearningPlatfrom.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * W8-01: an upstream error body can echo the prompt (lecture transcript), so the NIM client logs
 * the status only and keeps the body out of its logs and its exception message.
 */
@ExtendWith(OutputCaptureExtension.class)
class NvidiaNimServiceLoggingTest {

    private static final String SECRET = "zz-echoed-prompt-4410";
    private HttpServer server;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            byte[] body = ("{\"error\":\"bad prompt: " + SECRET + "\"}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(400, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void upstreamErrorBodyIsNeverLoggedOrRethrown(CapturedOutput output) {
        NvidiaNimService nim = new NvidiaNimService("test-key",
                "http://127.0.0.1:" + server.getAddress().getPort(), "test-model", new ObjectMapper());

        assertThatThrownBy(() -> nim.callChatCompletion(
                List.of(Map.of("role", "user", "content", "Lecture " + SECRET)), 0.2, 64))
                .satisfies(e -> assertThat(String.valueOf(e.getMessage())).doesNotContain(SECRET))
                .hasMessageContaining("400");

        assertThat(output.getOut()).contains("400").doesNotContain(SECRET);
    }

    /** W8-02: the per-call timeout is honoured, so a stalled upstream cannot hold a request. */
    @Test
    void perCallTimeoutIsHonoured() {
        server.createContext("/slow/chat/completions", exchange -> {
            try {
                Thread.sleep(3_000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        NvidiaNimService nim = new NvidiaNimService("test-key",
                "http://127.0.0.1:" + server.getAddress().getPort() + "/slow", "test-model", new ObjectMapper());

        long started = System.nanoTime();
        assertThatThrownBy(() -> nim.callChatCompletion(
                List.of(Map.of("role", "user", "content", "Lecture " + SECRET)), 0.2, 64, Duration.ofMillis(300)))
                .satisfies(e -> assertThat(String.valueOf(e.getMessage())).doesNotContain(SECRET));
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(2));
    }
}
