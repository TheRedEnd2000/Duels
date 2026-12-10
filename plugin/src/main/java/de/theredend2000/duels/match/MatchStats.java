package de.theredend2000.duels.match;

public class MatchStats {
    private int hits;
    private int combo;
    private int longestCombo;
    private double damageDealt;
    private int kills;

    public void hit(double damage) {
        hits++;
        combo++;
        damageDealt += damage;
        if (combo > longestCombo) longestCombo = combo;
    }

    public void resetCombo() {
        combo = 0;
    }

    public void kill() {
        kills++;
    }

    public int getHits() {
        return hits;
    }

    public int getCombo() {
        return combo;
    }

    public int getLongestCombo() {
        return longestCombo;
    }

    public double getDamageDealt() {
        return damageDealt;
    }

    public int getKills() {
        return kills;
    }
}
