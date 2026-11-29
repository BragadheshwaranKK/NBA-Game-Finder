package nba;

import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static nba.Team.*;
import static org.junit.jupiter.api.Assertions.*;

class GameRecommenderTest {
    final LocalDate week = LocalDate.of(2026, 12, 28);
    final Instant now = Instant.parse("2026-12-28T14:00:00Z");
    final Game game = new Game("g1", now.plusSeconds(7200), BOS, LAL);

    @ParameterizedTest
    @CsvSource({"599,401,1", "600,400,1", "601,399,0"})
    void checksUnroundedGap(int wins, int losses, int expected) {
        Map<Team, Standing> records = Map.of(BOS, new Standing(1, 1), LAL, new Standing(wins, losses));
        assertEquals(expected, GameRecommender.select(List.of(game), records, Set.of(BOS),
                10, false, week, now).size());
    }

    @Test void bothFavoritesAndShowAllWorkWithoutRecordsButOnlyForFavorites() {
        for (boolean showAll : List.of(true, false)) {
            assertEquals(1, picks(List.of(game, game), Set.of(BOS, LAL), showAll).size());
            assertTrue(picks(List.of(game), Set.of(NYK), showAll).isEmpty());
        }
        assertTrue(picks(List.of(game), Set.of(BOS), false).isEmpty());
        assertEquals(1, picks(List.of(game), Set.of(BOS), true).size());
        assertTrue(GameRecommender.select(List.of(game), Map.of(BOS, new Standing(0, 0),
                LAL, new Standing(1, 0)), Set.of(BOS), 100, false, week, now).isEmpty());
    }

    @Test void sortsAndUsesEasternWeekBoundariesAcrossTheYear() {
        Game sunday = new Game("late", Instant.parse("2027-01-04T04:59:00Z"), BOS, LAL);
        Game monday = new Game("next", Instant.parse("2027-01-04T05:00:00Z"), BOS, LAL);
        Game past = new Game("past", now.minusSeconds(1), BOS, LAL);
        Game started = new Game("started", now, BOS, LAL);
        assertEquals(week, GameRecommender.mondayOf(LocalDate.of(2027, 1, 3)));
        assertEquals(List.of(game, sunday), picks(List.of(sunday, monday, past, started, game),
                Set.of(BOS), true).stream().map(GameRecommender.Pick::game).toList());
    }

    private List<GameRecommender.Pick> picks(List<Game> games, Set<Team> favorites, boolean showAll) {
        return GameRecommender.select(games, Map.of(), favorites, 10, showAll, week, now);
    }
}
