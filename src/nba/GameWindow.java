package nba;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;

class GameWindow extends JFrame {
    private static final int LAST_WEEK = 4;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.US);
    private static final DateTimeFormatter TIPOFF = DateTimeFormatter.ofPattern("EEE MMM d, h:mm a", Locale.US);
    private final Clock clock;
    private final PreferencesFile preferences;
    private final JLabel weekLabel = new JLabel();
    private final JLabel favoritesLabel = new JLabel();
    private final JLabel status = new JLabel(" ");
    private final JButton previous = new JButton("Previous week");
    private final JButton next = new JButton("Next week");
    private final JButton refresh = new JButton("Refresh");
    private final JSpinner threshold = new JSpinner(new SpinnerNumberModel(
            GameRecommender.DEFAULT_THRESHOLD, 0, 100, 1));
    private final JCheckBox showAll = new JCheckBox("Show all games involving my teams");
    private final JLabel message = new JLabel("", SwingConstants.CENTER);
    private final DefaultTableModel rows = new DefaultTableModel(
            new String[]{"Tipoff (Eastern)", "Away team (W-L)", "Home team (W-L)", "Recommendation"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(rows);
    private String selectionBeforeReload;
    private final CardLayout cards = new CardLayout();
    private final JPanel results = new JPanel(cards);
    private final JPanel controls = new JPanel();
    private LocalDate currentMonday;
    private int weekOffset;
    private Set<Team> favorites;
    private NbaApiClient client;
    private SwingWorker<WeekData, Void> worker;
    private WeekData data;
    private List<GameRecommender.Pick> displayed = List.of();

    GameWindow(AppSettings settings, PreferencesFile preferences, NbaApiClient client, Clock clock) {
        super("NBA Game Finder");
        this.clock = clock.withZone(GameRecommender.GAME_ZONE);
        this.favorites = settings.favorites();
        this.preferences = preferences;
        threshold.setValue(settings.threshold());
        threshold.setEnabled(!settings.showAll());
        showAll.setSelected(settings.showAll());
        this.client = client;
        currentMonday = GameRecommender.mondayOf(LocalDate.now(this.clock));
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel page = new JPanel(new BorderLayout(0, 12));
        page.setBorder(new EmptyBorder(16, 18, 12, 18));
        setContentPane(page);
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        controls.add(header());
        controls.add(weekNavigation());
        controls.add(filterControls());
        page.add(controls, BorderLayout.NORTH);

        table.setRowHeight(34);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setReorderingAllowed(false);
        table.setShowVerticalLines(false);
        table.getColumnModel().getColumn(3).setPreferredWidth(140);
        Watchlist watchlist = preferences.watchlist();
        JButton saveGame = new JButton("Save to watchlist");
        saveGame.setEnabled(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(event -> saveGame.setEnabled(table.getSelectedRow() >= 0));
        saveGame.addActionListener(event -> {
            int row = table.getSelectedRow();
            if (row < 0) return;
            Game game = displayed.get(table.convertRowIndexToModel(row)).game();
            try {
                watchlist.save(game);
                status.setText("Saved " + game.away().name() + " at " + game.home().name() + " to your watchlist.");
            } catch (IOException e) {
                status.setText("Could not save this game. Please try again.");
            }
        });
        JPanel matches = new JPanel(new BorderLayout());
        matches.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(saveGame);
        matches.add(actions, BorderLayout.SOUTH);
        results.add(matches, "table");
        results.add(message, "message");
        JTabbedPane tabs = new JTabbedPane();
        JPanel weekly = new JPanel(new BorderLayout());
        weekly.add(results, BorderLayout.CENTER);
        tabs.addTab("Weekly games", weekly);
        WatchlistPanel saved = new WatchlistPanel(watchlist);
        tabs.addTab("Watchlist", saved);
        page.add(tabs, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.add(status, BorderLayout.CENTER);
        refresh.addActionListener(event -> reload());
        footer.add(refresh, BorderLayout.EAST);
        weekly.add(footer, BorderLayout.SOUTH);
        tabs.addChangeListener(event -> {
            boolean viewingSaved = tabs.getSelectedComponent() == saved;
            controls.setVisible(!viewingSaved);
            if (viewingSaved) saved.reload();
        });
        setSize(990, 560);
        setMinimumSize(new Dimension(780, 420));
        setLocationRelativeTo(null);

        Timer minute = new Timer(60_000, event -> {
            if (!GameRecommender.mondayOf(LocalDate.now(this.clock)).equals(currentMonday)) {
                reload();
            } else if (data != null) {
                renderGames();
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent event) { minute.start(); }
            @Override public void windowClosed(WindowEvent event) {
                minute.stop();
                if (worker != null) worker.cancel(true);
            }
        });
    }

    private JPanel header() {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        JLabel title = new JLabel("NBA Game Finder");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 28f));
        row.add(title, BorderLayout.WEST);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton edit = new JButton("Edit teams");
        edit.addActionListener(event -> editTeams());
        JButton key = new JButton("API key...");
        key.addActionListener(event -> enterKey());
        actions.add(favoritesLabel);
        actions.add(edit);
        actions.add(key);
        row.add(actions, BorderLayout.EAST);
        return row;
    }

    private JPanel weekNavigation() {
        JPanel row = new JPanel(new BorderLayout());
        weekLabel.setFont(weekLabel.getFont().deriveFont(Font.BOLD, 18f));
        row.add(weekLabel, BorderLayout.WEST);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        previous.addActionListener(event -> moveWeek(-1));
        next.addActionListener(event -> moveWeek(1));
        buttons.add(previous);
        buttons.add(next);
        row.add(buttons, BorderLayout.EAST);
        return row;
    }

    private JPanel filterControls() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 5));
        JLabel label = new JLabel("Maximum win percentage gap (points)");
        label.setLabelFor(threshold);
        row.add(label);
        row.add(threshold);
        row.add(Box.createHorizontalStrut(12));
        row.add(showAll);
        threshold.addChangeListener(event -> filtersChanged());
        showAll.addActionListener(event -> filtersChanged());
        return row;
    }

    private void filtersChanged() {
        threshold.setEnabled(!showAll.isSelected());
        if (data != null) renderGames();
        saveSettings();
    }

    void open() {
        setVisible(true);
        if (favorites.isEmpty() && !editTeams()) {
            dispose();
            return;
        }
        reload();
    }

    private boolean editTeams() {
        var selection = TeamPicker.choose(this, favorites);
        if (selection.isEmpty()) return false;
        favorites = Set.copyOf(selection.get());
        saveSettings();
        updateFavoriteLabel();
        if (data != null) renderGames();
        return true;
    }

    private void saveSettings() {
        try {
            preferences.save(new AppSettings(favorites, (Integer) threshold.getValue(), showAll.isSelected()));
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Preferences could not be saved. Your changes apply for this session.",
                    "Preferences", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void updateFavoriteLabel() {
        favoritesLabel.setText(favorites.size() + (favorites.size() == 1 ? " favorite" : " favorites"));
        favoritesLabel.setToolTipText(String.join(", ", favorites.stream().sorted().map(Team::fullName).toList()));
    }

    private void enterKey() {
        JPasswordField field = new JPasswordField(28);
        Object[] content = {"Enter your API Ninjas key for this session.", field};
        if (JOptionPane.showConfirmDialog(this, content, "API key", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            client = new NbaApiClient(new String(field.getPassword()));
            field.setText("");
            reload();
        }
    }

    private void moveWeek(int change) {
        weekOffset = Math.max(0, Math.min(LAST_WEEK, weekOffset + change));
        reload();
    }

    private String selectedGameId() {
        int row = table.getSelectedRow();
        return row < 0 ? null : displayed.get(table.convertRowIndexToModel(row)).game().id();
    }

    private void reload() {
        if (data != null) selectionBeforeReload = selectedGameId();
        if (worker != null) worker.cancel(true);
        worker = null;
        data = null;
        LocalDate today = LocalDate.now(clock);
        currentMonday = GameRecommender.mondayOf(today);
        LocalDate monday = currentMonday.plusWeeks(weekOffset);
        weekLabel.setText(DATE.format(monday) + " - " + DATE.format(monday.plusDays(6)));
        previous.setEnabled(weekOffset > 0);
        next.setEnabled(weekOffset < LAST_WEEK);
        updateFavoriteLabel();
        status.setText(" ");
        refresh.setEnabled(true);
        if (!client.hasKey()) {
            showMessage("Select API key... to connect your free API Ninjas account.");
            return;
        }
        showMessage("Loading NBA games...");
        refresh.setEnabled(false);
        NbaApiClient source = client;
        worker = new SwingWorker<>() {
            @Override protected WeekData doInBackground() throws Exception {
                return WeekData.load(source, monday, today);
            }

            @Override protected void done() {
                // Navigation can finish before the previous week's request returns.
                if (worker != this || isCancelled()) return;
                refresh.setEnabled(true);
                try {
                    data = get();
                    renderGames();
                } catch (ExecutionException e) {
                    showMessage(e.getCause().getMessage());
                    refresh.setText("Retry");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (CancellationException ignored) {
                    // A newer request owns the view.
                }
            }
        };
        worker.execute();
    }

    private void showMessage(String text) {
        rows.setRowCount(0);
        message.setText(text);
        cards.show(results, "message");
    }

    private void renderGames() {
        String selectedId = selectionBeforeReload != null ? selectionBeforeReload : selectedGameId();
        selectionBeforeReload = null;
        rows.setRowCount(0);
        displayed = GameRecommender.select(data.games(), data.standings(), favorites,
                (Integer) threshold.getValue(), showAll.isSelected(),
                currentMonday.plusWeeks(weekOffset), clock.instant());
        for (var pick : displayed) {
            Game game = pick.game();
            rows.addRow(new Object[]{TIPOFF.format(game.tipoff().atZone(GameRecommender.GAME_ZONE)),
                    teamText(game.away()), teamText(game.home()), pick.reason()});
            if (game.id().equals(selectedId)) {
                int row = table.convertRowIndexToView(rows.getRowCount() - 1);
                table.setRowSelectionInterval(row, row);
            }
        }
        if (displayed.isEmpty()) {
            showMessage(data.games().isEmpty() ? "No upcoming NBA games this week."
                    : "No upcoming games match your teams and filters this week.");
        } else {
            cards.show(results, "table");
        }
        refresh.setText(data.warning().isEmpty() ? "Refresh" : "Retry");
        status.setText(data.warning().isEmpty()
                ? displayed.size() + (displayed.size() == 1 ? " game" : " games") + " | All times Eastern"
                : data.warning());
    }

    private String teamText(Team team) {
        Standing standing = data.standings().get(team);
        return team.fullName() + (standing == null ? " (record unavailable)" : " (" + standing.recordText() + ")");
    }
}
