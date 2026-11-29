package nba;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

record WeekData(List<Game> games, Map<Team, Standing> standings, String warning) {
    static WeekData load(NbaApiClient client, LocalDate monday, LocalDate today)
            throws IOException, InterruptedException {
        LocalDate first = today.isAfter(monday) ? today : monday;
        List<Game> games = client.schedule(first, monday.plusDays(6));
        if (games.isEmpty()) {
            return new WeekData(games, Map.of(), "");
        }
        try {
            return new WeekData(games, client.standings(), "");
        } catch (IOException e) {
            // Two favorites and Show All still qualify even when standings are offline.
            return new WeekData(games, Map.of(), "Standings unavailable. " + e.getMessage());
        }
    }
}
