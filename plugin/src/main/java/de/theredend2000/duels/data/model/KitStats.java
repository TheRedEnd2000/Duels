package de.theredend2000.duels.data.model;

public class KitStats {
    private int elo;
    private int wins;
    private int losses;

    public KitStats(int elo, int wins, int losses) {
        this.elo = elo;
        this.wins = wins;
        this.losses = losses;
    }

    public int getElo() {
        return elo;
    }

    public void setElo(int elo) {
        this.elo = Math.max(0, elo);
    }

    public int getWins() {
        return wins;
    }

    public void setWins(int wins) {
        this.wins = Math.max(0, wins);
    }

    public int getLosses() {
        return losses;
    }

    public void setLosses(int losses) {
        this.losses = Math.max(0, losses);
    }
}
