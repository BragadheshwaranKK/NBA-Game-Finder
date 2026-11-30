package nba;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

final class PreferencesFile {
    private final Path path;

    PreferencesFile(Path path) {
        this.path = path.toAbsolutePath();
    }

    Watchlist watchlist() {
        return new Watchlist(path.resolveSibling("watchlist.properties"));
    }

    AppSettings load() throws IOException {
        Properties properties = new Properties();
        try (var input = Files.newInputStream(path)) {
            properties.load(input);
        } catch (NoSuchFileException e) {
            return AppSettings.defaults();
        } catch (IllegalArgumentException e) {
            throw new IOException("The preferences file could not be read.", e);
        }
        Set<Team> favorites = EnumSet.noneOf(Team.class);
        for (String id : properties.getProperty("favorites", "").split(",")) {
            Team.fromId(id.strip()).ifPresent(favorites::add);
        }
        int threshold = GameRecommender.DEFAULT_THRESHOLD;
        try {
            int value = Integer.parseInt(properties.getProperty("threshold", ""));
            if (value >= 0 && value <= 100) threshold = value;
        } catch (NumberFormatException ignored) {
            // A missing or invalid filter should not discard valid team choices.
        }
        return new AppSettings(favorites, threshold, Boolean.parseBoolean(properties.getProperty("showAll")));
    }

    void save(AppSettings settings) throws IOException {
        Properties properties = new Properties();
        properties.setProperty("favorites", settings.favorites().stream().sorted()
                .map(Team::id).collect(Collectors.joining(",")));
        properties.setProperty("threshold", Integer.toString(settings.threshold()));
        properties.setProperty("showAll", Boolean.toString(settings.showAll()));
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "prefs-", ".tmp");
        try {
            try (var out = Files.newOutputStream(temp)) {
                properties.store(out, "NBA Game Finder");
            }
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
