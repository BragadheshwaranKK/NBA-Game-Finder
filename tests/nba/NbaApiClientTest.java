package nba;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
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

    @Test void readsUtcTipoffAndSkipsClosedOrUndecidedMatchups() throws Exception {
        respond("basketballgames", 200, """
                [{"game_id":"lakers-at-boston","start_time":"2026-12-01T01:00:00Z","status":"scheduled",
                  "away_team":{"team_id":"nba-lal"},"home_team":{"team_id":"nba-bos"}},
                 {"status":"postponed"},
                 {"game_id":"cup-slot","status":"scheduled","start_time":"2026-12-01T02:00:00Z",
                  "away_team":{"team_id":"nba-tbd"},"home_team":{"team_id":"nba-nyk"}}]
                """);
        LocalDate day = LocalDate.of(2026, 11, 30);
        assertEquals(List.of(new Game("lakers-at-boston", Instant.parse("2026-12-01T01:00:00Z"),
                Team.LAL, Team.BOS)), client.schedule(day, day));
        assertEquals("league=nba&date=2026-11-30&status=scheduled", query.get());
    }

    @Test void handlesEmptyDayAndBadTime() throws Exception {
        LocalDate day = LocalDate.of(2026, 11, 30);
        respond("basketballgames", 200, "[]");
        assertTrue(client.schedule(day, day).isEmpty());
        server.removeContext("/v1/basketballgames");
        respond("basketballgames", 200, """
                [{"game_id":"x","status":"scheduled","start_time":"bad",
                "away_team":{"team_id":"nba-bos"},"home_team":{"team_id":"nba-lal"}}]
                """);
        assertThrows(IOException.class, () -> client.schedule(day, day));
    }
}
