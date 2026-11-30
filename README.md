# NBA Game Finder

NBA Game Finder is a Java Swing desktop app for finding upcoming, competitive games involving your favorite NBA teams.

## The Problem

A full NBA schedule includes dozens of games each week. This app helps fans choose which of their teams’ upcoming games to watch by comparing the opponents’ current records.

## How It Works

Choose one or more of the 30 NBA teams on first launch. The home screen opens to the current Monday–Sunday week. Use **Next week** to look up to four weeks ahead or **Edit teams** to change favorites. Dates and tipoffs use US Eastern time.

- A game needs at least one favorite and a future tipoff in the selected week.
- With one favorite, the default maximum difference in winning percentage is **10 percentage points**, including exactly 10. Adjust the number to narrow or broaden the results.
- Two favorites always qualify. **Show all games involving my teams** includes every upcoming matchup involving a favorite.
- A missing or 0–0 record has no winning percentage. Both-favorites and Show All still work. If the standings request fails, the app shows the available matchups and offers **Retry**.
- Records are season wins and losses. Results appear once per game, earliest first. Editing a filter or favorite reuses the loaded week.

Select a row under **Weekly games** and click **Save to watchlist**. Open **Watchlist** to see saved matchups by tipoff or remove a selected game. Bookmarks preserve the teams and tipoff as they were when saved and remain available offline after restarting. Saving the same game again updates its entry. The app stores bookmarks in `watchlist.properties` beside your preferences.

![Student-created system flowchart for NBA Game Finder](docs/SystemDiagram.png)

## Setup and run

1. Install Git, a **JDK 17 or newer**, and **Apache Maven 3.9 or newer**. In a new terminal, run `java -version` and `mvn -version`. Maven should report a Java version of at least 17. [JDK downloads](https://adoptium.net/temurin/releases/) · [Maven installation](https://maven.apache.org/install.html)
2. Get a free API Ninjas key for the current season’s games and standings. The desktop app uses the key for direct requests to API Ninjas. [NBA API and free key](https://api-ninjas.com/api/nba)
3. In PowerShell, Terminal, or a shell with Git and Maven available, run the following commands. The first build downloads the dependencies.

   ```sh
   git clone https://github.com/BragadheshwaranKK/NBA-Game-Finder.git
   cd NBA-Game-Finder
   mvn clean verify
   java -jar target/nba-game-finder.jar
   ```

4. Choose your teams, click **OK**, then click **API key…** and paste the key. The app keeps a key entered this way in memory until the window closes. If you already set the `API_NINJAS_KEY` environment variable before launching, the app reads it automatically.

Once built, the JAR includes Gson. To run a downloaded copy, open a terminal in its folder and run `java -jar nba-game-finder.jar` with Java 17 or later. The app requires a desktop display and internet access to retrieve games.

### Example input and output

Choose **Boston Celtics**, set the maximum gap to **10**, and leave Show All unchecked. In the automated test with illustrative standings, the window displays this row.

| Tipoff (Eastern) | Away team (W–L) | Home team (W–L) | Recommendation |
| --- | --- | --- | --- |
| Sun Dec 27, 4:00 PM | Boston Celtics (6–4) | Los Angeles Lakers (5–5) | 10.0 percentage points apart |

Changing the gap to **9** hides the row. Selecting Show All brings it back. The app obtains the actual games and records when you load a week.

## Tech stack and storage

- Java 17, Swing for the GUI, Java HttpClient for HTTPS, and Gson for JSON.
- Maven builds an executable JAR and runs JUnit 5 tests. The project can be opened in VS Code.
- API Ninjas provides the week’s schedule through `/v1/basketballgames` and current team records through `/v1/basketballstandings`. Requests use `league=nba`. Team IDs connect the two responses. [Basketball API reference](https://api-ninjas.com/api/basketball)
- The app saves favorite team IDs, threshold, and Show All in `.nba-game-finder/preferences.properties` inside your user home folder. The file contains only these preferences.

## Testing

Run `mvn test` for the test suite. The tests run against a local HTTP server with controlled data and need no API key. Coverage includes the 10-point boundary, unrelated games, two favorites, missing records, unavailable services, saved preferences, and weeks spanning New Year. On a desktop, the suite also opens Swing windows to verify the table, filters, navigation, retry, and restart. Headless runs skip only the window tests. On Linux with Xvfb installed, use `xvfb-run -a mvn clean verify` to run all tests.

## Roadmap

- [x] Set up the Java project and Git repository.
- [x] Model teams, season records, and scheduled matchups.
- [x] Implement and test the recommendation rules.
- [x] Retrieve NBA standings.
- [x] Retrieve upcoming games and match them to team records.
- [x] Select and edit favorite teams.
- [x] Display games by week with future-week navigation.
- [x] Adjust the threshold and toggle Show All.
- [x] Save preferences and test the complete application.
- [x] Bookmark games in a personal watchlist (Schedule feature).

### Future plans

- [ ] Send notifications before recommended games start.
- [ ] Select favorite NBA players and find games where they play.

## Project files

- [Source](src/nba) and [tests](tests/nba)
- [Eisenhower Matrix](docs/eisenhower-matrix.md) and [completed PDF](docs/MVPEisenhower.pdf)
- [System diagram](docs/SystemDiagram.png) and [editable draw.io source](docs/SystemDiagram.drawio)
