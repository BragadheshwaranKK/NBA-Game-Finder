package nba;

import javax.swing.*;
import java.awt.*;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class TeamPicker extends JPanel {
    private final Map<Team, JCheckBox> boxes = new EnumMap<>(Team.class);

    TeamPicker(Set<Team> current) {
        super(new GridLayout(0, 2, 12, 1));
        for (Team team : Team.values()) {
            JCheckBox box = new JCheckBox(team.fullName(), current.contains(team));
            boxes.put(team, box);
            add(box);
        }
    }

    Set<Team> selected() {
        Set<Team> selected = EnumSet.noneOf(Team.class);
        boxes.forEach((team, box) -> {
            if (box.isSelected()) {
                selected.add(team);
            }
        });
        return selected;
    }

    static Optional<Set<Team>> choose(Component parent, Set<Team> current) {
        TeamPicker picker = new TeamPicker(current);
        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.add(new JLabel("Choose one or more teams to follow."), BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(picker);
        scroll.setPreferredSize(new Dimension(415, 350));
        content.add(scroll, BorderLayout.CENTER);
        while (JOptionPane.showConfirmDialog(parent, content, "Favorite teams",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            if (!picker.selected().isEmpty()) {
                return Optional.of(picker.selected());
            }
            JOptionPane.showMessageDialog(parent, "Choose at least one team to continue.");
        }
        return Optional.empty();
    }
}
