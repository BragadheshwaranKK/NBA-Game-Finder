package nba;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

// Keep a snapshot so saved matchups remain readable between weeks and offline.
final class Watchlist {
    private final Path file;

    Watchlist(Path file) {
        this.file = file;
    }

    List<Game> games() throws IOException {
        Properties entries = read();
        List<Game> games = new ArrayList<>();
        try {
            for (String id : entries.stringPropertyNames()) {
                String[] fields = entries.getProperty(id).split(" ");
                if (fields.length != 3) throw new IllegalArgumentException();
                games.add(new Game(id, Instant.parse(fields[0]), Team.valueOf(fields[1]), Team.valueOf(fields[2])));
            }
        } catch (IllegalArgumentException | java.time.DateTimeException e) {
            throw new IOException("Could not read saved matchups.", e);
        }
        games.sort(Comparator.comparing(Game::tipoff).thenComparing(Game::id));
        return games;
    }

    void save(Game game) throws IOException {
        update(game.id(), game.tipoff() + " " + game.away().name() + " " + game.home().name());
    }

    void remove(String id) throws IOException {
        update(id, null);
    }

    private Properties read() throws IOException {
        Properties entries = new Properties();
        try (var in = Files.newInputStream(file)) {
            entries.load(in);
        } catch (NoSuchFileException ignored) {
            // The first bookmark creates the file.
        } catch (IllegalArgumentException e) {
            throw new IOException("Could not read the watchlist.", e);
        }
        return entries;
    }

    private void update(String id, String value) throws IOException {
        Files.createDirectories(file.getParent());
        // Coordinate independent app instances when editing the same list.
        try (var channel = FileChannel.open(file.resolveSibling("watchlist.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE); var lock = channel.lock()) {
            Properties entries = read();
            if (value == null) entries.remove(id);
            else entries.setProperty(id, value);
            Path temp = Files.createTempFile(file.getParent(), "watchlist-", ".tmp");
            try {
                try (var out = Files.newOutputStream(temp)) {
                    entries.store(out, "NBA Game Finder watchlist");
                }
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        }
    }
}
