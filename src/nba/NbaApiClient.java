package nba;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;

public final class NbaApiClient {
    private final URI base;
    private final String key;
    private final HttpClient http;
    private final Gson gson = new Gson();

    public NbaApiClient(String key) {
        this(URI.create("https://api.api-ninjas.com/v1/"), key);
    }

    NbaApiClient(URI base, String key) {
        this.base = base;
        this.key = key == null ? "" : key.strip();
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    }

    boolean hasKey() {
        return !key.isEmpty();
    }

    private record ApiTeam(String team_id) {}
    private record StandingRow(ApiTeam team, Integer wins, Integer losses) {}
    private record GameRow(String game_id, String start_time, String status,
                           ApiTeam away_team, ApiTeam home_team) {}

    public List<Game> schedule(LocalDate firstDay, LocalDate lastDay) throws IOException, InterruptedException {
        List<Game> games = new ArrayList<>();
        for (LocalDate day = firstDay; !day.isAfter(lastDay); day = day.plusDays(1)) {
            // A single NBA day fits within the free plan's 50-game page.
            GameRow[] rows = get("basketballgames?league=nba&date=" + day + "&status=scheduled", GameRow[].class);
            for (GameRow row : rows) {
                if (row == null || row.status() == null) {
                    throw new IOException("The schedule response is missing a game status. Please retry.");
                }
                if (!"scheduled".equals(row.status())) {
                    continue;
                }
                if (row.game_id() == null || row.game_id().isBlank() || row.away_team() == null
                        || row.home_team() == null || row.start_time() == null) {
                    throw new IOException("The schedule contains an incomplete matchup. Please retry.");
                }
                var away = Team.fromId(row.away_team().team_id());
                var home = Team.fromId(row.home_team().team_id());
                // The league can list a cup or playoff slot before both opponents are known.
                if (away.isPresent() && home.isPresent()) {
                    try {
                        games.add(new Game(row.game_id(), Instant.parse(row.start_time()), away.get(), home.get()));
                    } catch (DateTimeParseException e) {
                        throw new IOException("API Ninjas returned an invalid tipoff time. Please retry.", e);
                    }
                }
            }
        }
        return games;
    }

    public Map<Team, Standing> standings() throws IOException, InterruptedException {
        StandingRow[] rows = get("basketballstandings?league=nba", StandingRow[].class);
        Map<Team, Standing> records = new EnumMap<>(Team.class);
        for (StandingRow row : rows) {
            if (row == null || row.team() == null || row.team().team_id() == null) {
                throw new IOException("The standings response is missing a team ID. Please retry.");
            }
            if (row.wins() != null && row.losses() != null && row.wins() >= 0 && row.losses() >= 0) {
                Team.fromId(row.team().team_id()).ifPresent(team ->
                        records.put(team, new Standing(row.wins(), row.losses())));
            }
        }
        return records;
    }

    private <T> T get(String path, Class<T> type) throws IOException, InterruptedException {
        if (key.isEmpty() || !key.chars().allMatch(c -> c >= 33 && c <= 126)) {
            throw new IOException("Enter a valid API Ninjas key to load NBA data.");
        }
        HttpRequest request = HttpRequest.newBuilder(base.resolve(path))
                .header("X-Api-Key", key).header("Accept", "application/json")
                .timeout(Duration.ofSeconds(12)).GET().build();
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IOException("Could not reach API Ninjas. Check your connection and retry.", e);
        }
        if (response.statusCode() != 200) {
            String message = switch (response.statusCode()) {
                case 400, 401, 403 -> "API Ninjas rejected the request. Check your API key and access.";
                case 429 -> "API Ninjas reached its request limit. Try again later.";
                default -> "API Ninjas returned HTTP " + response.statusCode() + ". Please retry.";
            };
            throw new IOException(message);
        }
        try {
            T result = gson.fromJson(response.body(), type);
            if (result == null) {
                throw new IOException("API Ninjas returned an empty response. Please retry.");
            }
            return result;
        } catch (JsonParseException e) {
            throw new IOException("API Ninjas returned unreadable data. Please retry.", e);
        }
    }
}
