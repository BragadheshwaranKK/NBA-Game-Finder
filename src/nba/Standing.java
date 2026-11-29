package nba;

import java.util.OptionalDouble;

public record Standing(int wins, int losses) {
    public Standing {
        if (wins < 0 || losses < 0) {
            throw new IllegalArgumentException("Wins and losses must be nonnegative.");
        }
    }

    public OptionalDouble winPercentage() {
        double played = (double) wins + losses;
        return played == 0 ? OptionalDouble.empty() : OptionalDouble.of(100.0 * wins / played);
    }

    public String recordText() {
        return wins + "–" + losses;
    }
}
