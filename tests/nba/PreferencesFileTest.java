package nba;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class PreferencesFileTest {
    @TempDir Path directory;

    @Test void roundTripsTeamsThresholdAndToggleAndOverwritesPriorValues() throws Exception {
        Path path = directory.resolve("nested/preferences.properties");
        PreferencesFile file = new PreferencesFile(path);
        assertEquals(AppSettings.defaults(), file.load());
        var initial = new AppSettings(Set.of(Team.BOS, Team.LAL), 15, true);
        file.save(initial);
        assertEquals(initial, new PreferencesFile(path).load());
        var edited = new AppSettings(Set.of(Team.MIA), 0, false);
        file.save(edited);
        assertEquals(edited, file.load());
    }

    @Test void ignoresUnknownTeamsAndResetsInvalidThreshold() throws Exception {
        Path path = directory.resolve("prefs.properties");
        Files.writeString(path, "favorites=nba-bos,nba-unknown\nthreshold=101\nshowAll=true\n");
        assertEquals(new AppSettings(Set.of(Team.BOS), 10, true), new PreferencesFile(path).load());
    }
}
