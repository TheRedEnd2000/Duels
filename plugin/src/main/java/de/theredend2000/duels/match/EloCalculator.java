package de.theredend2000.duels.match;

public final class EloCalculator {
    private EloCalculator() {
    }

    public static double expected(int eloA, int eloB) {
        return 1.0D / (1.0D + Math.pow(10.0D, (eloB - eloA) / 400.0D));
    }

    public static int change(int winnerElo, int loserElo, int kFactor, int min, int max) {
        int change = (int) Math.round(kFactor * (1.0D - expected(winnerElo, loserElo)));
        return Math.max(min, Math.min(max, change));
    }
}
