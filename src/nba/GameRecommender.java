package nba;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

public final class GameRecommender {
    public static final int DEFAULT_THRESHOLD = 10;
    public static final ZoneId GAME_ZONE = ZoneId.of("America/New_York");

    public record Pick(Game game, String reason) {}

    public static LocalDate mondayOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public static List<Pick> select(List<Game> schedule, Map<Team, Standing> records,
                                    Set<Team> favorites, int threshold, boolean showAll,
                                    LocalDate monday, Instant now) {
        List<Pick> picks = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        LocalDate nextMonday = monday.plusWeeks(1);
        for (Game game : schedule) {
            LocalDate date = game.tipoff().atZone(GAME_ZONE).toLocalDate();
            boolean away = favorites.contains(game.away());
            boolean home = favorites.contains(game.home());
            if ((!away && !home) || !game.tipoff().isAfter(now)
                    || date.isBefore(monday) || !date.isBefore(nextMonday) || !seen.add(game.id())) {
                continue;
            }

            String reason;
            if (away && home) {
                reason = "Both teams are favorites";
            } else if (showAll) {
                reason = "Show all favorite-team games";
            } else {
                Standing a = records.get(game.away());
                Standing b = records.get(game.home());
                if (a == null || b == null || a.winPercentage().isEmpty() || b.winPercentage().isEmpty()) {
                    continue;
                }
                double gap = Math.abs(a.winPercentage().getAsDouble() - b.winPercentage().getAsDouble());
                // Two rounded binary divisions can put an exact threshold just above its integer value.
                if (gap > threshold + 1e-10) {
                    continue;
                }
                reason = String.format(Locale.US, "%.1f percentage points apart", gap);
            }
            picks.add(new Pick(game, reason));
        }
        picks.sort(Comparator.comparing(pick -> pick.game().tipoff()));
        return picks;
    }

    private GameRecommender() {}
}
