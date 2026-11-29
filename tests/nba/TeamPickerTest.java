package nba;

import javax.swing.*;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TeamPickerTest {
    @Test void restoresChecksAndReturnsEditedSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            TeamPicker picker = new TeamPicker(Set.of(Team.BOS, Team.LAL));
            assertEquals(30, picker.getComponentCount());
            assertEquals(Set.of(Team.BOS, Team.LAL), picker.selected());
            for (var component : picker.getComponents()) {
                JCheckBox box = (JCheckBox) component;
                if (box.getText().equals(Team.BOS.fullName())) {
                    box.doClick();
                }
            }
            assertEquals(Set.of(Team.LAL), picker.selected());
        });
    }
}
