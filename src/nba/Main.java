package nba;

import javax.swing.SwingUtilities;
import java.time.Clock;
import java.util.Set;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new GameWindow(Set.of(),
                new NbaApiClient(System.getenv("API_NINJAS_KEY")), Clock.systemUTC()).open());
    }
}
