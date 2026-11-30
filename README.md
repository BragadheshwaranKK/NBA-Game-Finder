# NBA Game Finder

NBA Game Finder is a Java Swing desktop app that recommends upcoming games involving your favorite teams. Browse the current week and up to four weeks ahead. Tipoff times are Eastern.

A game qualifies when both teams are favorites or their winning percentages are within the gap you choose. The default is 10 percentage points. For example, if Boston is a favorite, a 6–4 Boston team and a 5–5 opponent qualify at 10 points and drop out at 9. Select “Show all games involving my teams” to include every matchup with a favorite, even when records are unavailable.

Select a game and click “Save to watchlist” to keep it for later. The watchlist works offline. The app stores it and your preferences in the `.nba-game-finder` folder in your home directory.

## Run

1. Install JDK 17 or later and Maven 3.9 or later. From the repository directory, run `mvn clean verify`.
2. Start the app with `java -jar target/nba-game-finder.jar` and select your favorite teams.
3. Click “API key…” and enter an [API Ninjas key](https://api-ninjas.com/api/basketball) with access to basketball games and standings. You can also set `API_NINJAS_KEY` before launching. Loading schedules and records requires an internet connection.

Run `mvn test` to run the tests without an API key. The Swing window tests need a desktop display. On Linux you can run them with `xvfb-run -a mvn test`.

## Project design

The app uses Java HttpClient to fetch schedules and standings, Gson to read the responses, and JUnit 5 for tests. The original plan includes game reminders and favorite-player searches as future features.

[Eisenhower matrix (PDF)](docs/MVPEisenhower.pdf) · [System diagram](docs/SystemDiagram.png) · [Editable diagram](docs/SystemDiagram.drawio)
