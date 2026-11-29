package nba;

import java.time.Instant;

public record Game(String id, Instant tipoff, Team away, Team home) {
}
