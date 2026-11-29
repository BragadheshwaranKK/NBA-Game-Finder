package nba;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TeamTest {
    @Test void catalogContainsThirtyRoundTrippingIds() {
        assertEquals(30, Team.values().length);
        for (Team team : Team.values()) {
            assertEquals(team, Team.fromId(team.id()).orElseThrow());
        }
        assertTrue(Team.fromId("nba-tbd").isEmpty());
    }

    @Test void winsUseFloatingPointAndZeroGamesHaveNoPercentage() {
        assertEquals(100.0 / 3, new Standing(1, 2).winPercentage().orElseThrow(), 1e-12);
        assertTrue(new Standing(0, 0).winPercentage().isEmpty());
        assertEquals(0, new Standing(0, 2).winPercentage().orElseThrow());
    }
}
