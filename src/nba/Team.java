package nba;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum Team {
    ATL("Atlanta Hawks"), BOS("Boston Celtics"), BKN("Brooklyn Nets"),
    CHA("Charlotte Hornets"), CHI("Chicago Bulls"), CLE("Cleveland Cavaliers"),
    DAL("Dallas Mavericks"), DEN("Denver Nuggets"), DET("Detroit Pistons"),
    GSW("Golden State Warriors"), HOU("Houston Rockets"), IND("Indiana Pacers"),
    LAC("LA Clippers"), LAL("Los Angeles Lakers"), MEM("Memphis Grizzlies"),
    MIA("Miami Heat"), MIL("Milwaukee Bucks"), MIN("Minnesota Timberwolves"),
    NOP("New Orleans Pelicans"), NYK("New York Knicks"), OKC("Oklahoma City Thunder"),
    ORL("Orlando Magic"), PHI("Philadelphia 76ers"), PHX("Phoenix Suns"),
    POR("Portland Trail Blazers"), SAC("Sacramento Kings"), SAS("San Antonio Spurs"),
    TOR("Toronto Raptors"), UTA("Utah Jazz"), WAS("Washington Wizards");

    private final String fullName;
    private final String id;

    Team(String fullName) {
        this.fullName = fullName;
        this.id = "nba-" + name().toLowerCase(Locale.ROOT);
    }

    public String fullName() {
        return fullName;
    }

    public String id() {
        return id;
    }

    public static Optional<Team> fromId(String id) {
        return Arrays.stream(values()).filter(team -> team.id.equals(id)).findFirst();
    }
}
