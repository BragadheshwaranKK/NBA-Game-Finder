package nba;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class WatchlistPanel extends JPanel {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE MMM d, uuuu | h:mm a z", Locale.US)
            .withZone(GameRecommender.GAME_ZONE);
    private final Watchlist store;
    private final DefaultListModel<Game> model = new DefaultListModel<>();
    private final JList<Game> list = new JList<>(model);
    private final JLabel status = new JLabel();
    private final JButton remove = new JButton("Remove selected game");

    WatchlistPanel(Watchlist store) {
        super(new BorderLayout(8, 8));
        this.store = store;
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focus) {
                Game game = (Game) value;
                String text = WHEN.format(game.tipoff()) + "    " + game.away().fullName() + " at " + game.home().fullName();
                return super.getListCellRendererComponent(list, text, index, selected, focus);
            }
        });
        list.setFixedCellHeight(32);
        add(new JScrollPane(list), BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(status, BorderLayout.CENTER);
        footer.add(remove, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
        remove.setEnabled(false);
        list.addListSelectionListener(event -> remove.setEnabled(list.getSelectedValue() != null));
        remove.addActionListener(event -> {
            try {
                store.remove(list.getSelectedValue().id());
                reload();
            } catch (IOException e) {
                status.setText("Could not remove this game. Please try again.");
            }
        });
    }

    void reload() {
        model.clear();
        try {
            model.addAll(store.games());
            status.setText(model.isEmpty() ? "No saved games. Select a weekly game to add it here."
                    : model.size() + (model.size() == 1 ? " saved game" : " saved games"));
        } catch (IOException e) {
            status.setText("Could not read your watchlist. Reopen this tab to retry.");
        }
    }
}
