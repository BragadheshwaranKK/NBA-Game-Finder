package nba;

import javax.swing.JFrame;
import javax.swing.JLabel;
import java.util.Set;
import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("NBA Game Finder");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(780, 540);
            frame.setLocationRelativeTo(null);
            var picked = TeamPicker.choose(null, Set.of());
            if (picked.isPresent()) {
                frame.add(new JLabel("Favorite teams: " + picked.get().size()));
                frame.setVisible(true);
            } else {
                frame.dispose();
            }
        });
    }
}
