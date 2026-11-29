package nba;

import java.util.Set;

record AppSettings(Set<Team> favorites, int threshold, boolean showAll) {
    AppSettings {
        favorites = Set.copyOf(favorites);
        if (threshold < 0 || threshold > 100) {
            throw new IllegalArgumentException("Threshold must be between 0 and 100.");
        }
    }

    static AppSettings defaults() {
        return new AppSettings(Set.of(), GameRecommender.DEFAULT_THRESHOLD, false);
    }
}
