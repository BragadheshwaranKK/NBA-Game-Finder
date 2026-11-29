package nba;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

class NbaApiClientTest {
    HttpServer server;
    URI base;
    NbaApiClient client;
    final AtomicReference<String> query = new AtomicReference<>();
    final AtomicReference<String> header = new AtomicReference<>();

    @BeforeEach void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        base = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/");
        client = new NbaApiClient(base, "test-key");
        server.start();
    }

    @AfterEach void stopServer() {
        server.stop(0);
    }

    void respond(String path, int status, String body) {
        server.createContext("/v1/" + path, exchange -> {
            query.set(exchange.getRequestURI().getQuery());
            header.set(exchange.getRequestHeaders().getFirst("X-Api-Key"));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            try (var out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
    }

    @Test void readsRecordsUsingStableTeamIds() throws Exception {
        respond("basketballstandings", 200, """
                [{"team":{"team_id":"nba-bos"},"wins":16,"losses":4},
                 {"team":{"team_id":"nba-lal"},"wins":null,"losses":2}]
                """);
        assertEquals(Map.of(Team.BOS, new Standing(16, 4)), client.standings());
        assertEquals("league=nba", query.get());
        assertEquals("test-key", header.get());
    }

    @Test void explainsInvalidKeyAndThrottling() {
        assertTrue(assertThrows(IOException.class,
                () -> new NbaApiClient(base, "").standings()).getMessage().contains("key"));
        respond("basketballstandings", 403, "{}");
        assertTrue(assertThrows(IOException.class, client::standings).getMessage().contains("key"));
        server.removeContext("/v1/basketballstandings");
        respond("basketballstandings", 429, "{}");
        assertTrue(assertThrows(IOException.class, client::standings).getMessage().contains("limit"));
    }

    @Test void treatsMalformedPayloadAsAnError() {
        respond("basketballstandings", 200, "<unavailable>");
        assertThrows(IOException.class, client::standings);
    }
}
