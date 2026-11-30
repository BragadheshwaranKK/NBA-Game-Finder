package nba;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.net.*;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class GameWindowTest {
    @org.junit.jupiter.api.io.TempDir Path directory;
    final AtomicInteger requests = new AtomicInteger();
    final AtomicBoolean failSchedule = new AtomicBoolean();
    final AtomicBoolean failStandings = new AtomicBoolean();
    final AtomicBoolean includeEarlierGame = new AtomicBoolean();
    final Clock sunday = Clock.fixed(Instant.parse("2026-12-27T17:00:00Z"), ZoneOffset.UTC);
    HttpServer server;
    GameWindow window;

    @BeforeEach void start() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Desktop integration test requires a display");
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/", exchange -> {
            requests.incrementAndGet();
            boolean standings = exchange.getRequestURI().getPath().endsWith("standings");
            String response = standings ? """
                    [{"team":{"team_id":"nba-bos"},"wins":6,"losses":4},
                     {"team":{"team_id":"nba-lal"},"wins":5,"losses":5}]
                    """ : "[]";
            if (!standings && exchange.getRequestURI().getQuery().contains("date=2026-12-27")) {
                response = """
                    [{"game_id":"fixture","start_time":"2026-12-27T21:00:00Z","status":"scheduled",
                      "away_team":{"team_id":"nba-bos"},"home_team":{"team_id":"nba-lal"}}]
                    """;
            }
            if (includeEarlierGame.get() && response.contains("\"fixture\"")) {
                response = response.replace("[", """
                        [{"game_id":"early","start_time":"2026-12-27T19:00:00Z","status":"scheduled",
                          "away_team":{"team_id":"nba-bos"},"home_team":{"team_id":"nba-nyk"}},
                        """);
            }
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            boolean failure = standings ? failStandings.get() : failSchedule.get();
            exchange.sendResponseHeaders(failure ? 503 : 200, bytes.length);
            try (var out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
    }

    void open(Set<Team> favorites) throws Exception {
        URI base = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/");
        edt(() -> {
            AppSettings settings = new AppSettings(favorites, GameRecommender.DEFAULT_THRESHOLD, false);
            window = new GameWindow(settings, new PreferencesFile(directory.resolve("prefs.properties")),
                    new NbaApiClient(base, "fixture-key"), sunday);
            window.open();
            return null;
        });
    }

    @AfterEach void close() throws Exception {
        if (window != null) edt(() -> { window.dispose(); return null; });
        if (server != null) server.stop(0);
    }

    @Test void showsTipoffRecordsReasonAndNextWeekEmptyState() throws Exception {
        open(Set.of(Team.BOS));
        await(() -> table().getRowCount() == 1);
        assertEquals("Sun Dec 27, 4:00 PM", edt(() -> table().getValueAt(0, 0)));
        assertEquals("Boston Celtics (6-4)", edt(() -> table().getValueAt(0, 1)));
        assertEquals("10.0 percentage points apart", edt(() -> table().getValueAt(0, 3)));
        click("Next week");
        await(() -> visibleLabel("No upcoming NBA games this week."));
        click("Previous week");
        await(() -> table().getRowCount() == 1);
    }

    @Test void keepsSelectedGameWhenItsRowMoves() throws Exception {
        includeEarlierGame.set(true);
        open(Set.of(Team.BOS));
        await(() -> table().getRowCount() == 1);
        edt(() -> { table().setRowSelectionInterval(0, 0); return null; });
        click("Show all games involving my teams");
        assertEquals(1, edt(() -> table().getSelectedRow()));
        click("Refresh");
        await(() -> table().getRowCount() == 2);
        assertEquals(1, edt(() -> table().getSelectedRow()));
        click("Save to watchlist");
        var saved = new PreferencesFile(directory.resolve("prefs.properties")).watchlist().games();
        assertEquals("fixture", saved.get(0).id());
    }

    @Test void recoversFromOutageViaRetry() throws Exception {
        failSchedule.set(true);
        open(Set.of(Team.BOS));
        await(() -> visibleLabel("API Ninjas returned HTTP 503. Please retry."));
        failSchedule.set(false);
        click("Retry");
        await(() -> table().getRowCount() == 1);
    }

    @Test void thresholdAndShowAllRefilterWithoutFetchingAgain() throws Exception {
        open(Set.of(Team.BOS));
        await(() -> table().getRowCount() == 1);
        int loaded = requests.get();
        edt(() -> { components(window, JSpinner.class).get(0).setValue(9); return null; });
        await(() -> visibleLabel("No upcoming games match your teams and filters this week."));
        click("Show all games involving my teams");
        await(() -> table().getRowCount() == 1);
        assertEquals("Show all favorite-team games", edt(() -> table().getValueAt(0, 3)));
        assertEquals(loaded, requests.get());
    }

    @Test void bothFavoritesSurviveUnavailableStandings() throws Exception {
        failStandings.set(true);
        open(Set.of(Team.BOS, Team.LAL));
        await(() -> table().getRowCount() == 1);
        assertEquals("Both teams are favorites", edt(() -> table().getValueAt(0, 3)));
        assertEquals("Boston Celtics (record unavailable)", edt(() -> table().getValueAt(0, 1)));
    }

    @Test void reopensWithSavedFilters() throws Exception {
        open(Set.of(Team.LAL));
        await(() -> table().getRowCount() == 1);
        edt(() -> { components(window, JSpinner.class).get(0).setValue(4); return null; });
        click("Show all games involving my teams");
        edt(() -> { window.dispose(); return null; });
        var prefs = new PreferencesFile(directory.resolve("prefs.properties"));
        URI base = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/");
        edt(() -> {
            window = new GameWindow(prefs.load(), prefs, new NbaApiClient(base, "fixture-key"), sunday);
            window.open();
            return null;
        });
        await(() -> table().getRowCount() == 1);
        assertEquals("Show all favorite-team games", edt(() -> table().getValueAt(0, 3)));
        assertEquals(4, edt(() -> components(window, JSpinner.class).get(0).getValue()));
        assertTrue(edt(() -> visibleLabel("1 favorite")));
    }

    @Test void bookmarksOnceAndReopensAndRemovesOffline() throws Exception {
        open(Set.of(Team.BOS));
        await(() -> table().getRowCount() == 1);
        edt(() -> { table().setRowSelectionInterval(0, 0); return null; });
        click("Save to watchlist");
        click("Save to watchlist");
        edt(() -> { window.dispose(); return null; });
        failSchedule.set(true);
        open(Set.of(Team.BOS));
        edt(() -> {
            components(window, JTabbedPane.class).get(0).setSelectedIndex(1);
            JList<?> list = components(window, JList.class).get(0);
            assertEquals(1, list.getModel().getSize());
            Game saved = (Game) list.getModel().getElementAt(0);
            assertEquals(Team.BOS, saved.away());
            assertEquals(Team.LAL, saved.home());
            list.setSelectedIndex(0);
            return null;
        });
        click("Remove selected game");
        await(() -> visibleLabel("No saved games. Select a weekly game to add it here."));
        assertTrue(new PreferencesFile(directory.resolve("prefs.properties")).watchlist().games().isEmpty());
    }

    void click(String text) throws Exception {
        edt(() -> {
            components(window, AbstractButton.class).stream().filter(b -> text.equals(b.getText()))
                    .findFirst().orElseThrow().doClick();
            return null;
        });
    }

    JTable table() {
        return components(window, JTable.class).get(0);
    }

    boolean visibleLabel(String text) {
        return components(window, JLabel.class).stream().anyMatch(label ->
                text.equals(label.getText()) && label.isShowing());
    }

    static <T extends Component> List<T> components(Container parent, Class<T> type) {
        var found = new java.util.ArrayList<T>();
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child)) found.add(type.cast(child));
            if (child instanceof Container container) found.addAll(components(container, type));
        }
        return found;
    }

    static <T> T edt(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    static void await(Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (System.nanoTime() < deadline) {
            if (edt(condition)) return;
            Thread.sleep(20);
        }
        fail("Timed out waiting for the expected Swing state");
    }
}
