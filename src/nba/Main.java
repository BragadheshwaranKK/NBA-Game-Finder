package nba;

import javax.swing.SwingUtilities;
import javax.swing.JOptionPane;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            PreferencesFile preferences = new PreferencesFile(Path.of(
                    System.getProperty("user.home"), ".nba-game-finder", "preferences.properties"));
            AppSettings settings;
            try {
                settings = preferences.load();
            } catch (IOException e) {
                settings = AppSettings.defaults();
                JOptionPane.showMessageDialog(null, "Your preferences could not be loaded. Choose your teams again.",
                        "Preferences", JOptionPane.WARNING_MESSAGE);
            }
            new GameWindow(settings, preferences,
                    new NbaApiClient(System.getenv("API_NINJAS_KEY")), Clock.systemUTC()).open();
        });
    }
}
