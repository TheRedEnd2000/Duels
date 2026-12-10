package de.theredend2000.duels.data.model;

import java.util.Locale;

public enum StatType {
    ELO("elo"),
    WINS("wins"),
    LOSSES("losses"),
    DRAWS("draws"),
    KILLS("kills"),
    DEATHS("deaths"),
    WINSTREAK("winstreak"),
    BEST_WINSTREAK("best_winstreak"),
    MATCHES("matches");

    private final String key;

    StatType(String key) {
        this.key = key;
    }

    public String getKey() {
        return key;
    }

    public int get(PlayerData data) {
        switch (this) {
            case ELO:
                return data.getElo();
            case WINS:
                return data.getWins();
            case LOSSES:
                return data.getLosses();
            case DRAWS:
                return data.getDraws();
            case KILLS:
                return data.getKills();
            case DEATHS:
                return data.getDeaths();
            case WINSTREAK:
                return data.getWinstreak();
            case BEST_WINSTREAK:
                return data.getBestWinstreak();
            case MATCHES:
                return data.getMatches();
            default:
                return 0;
        }
    }

    public void set(PlayerData data, int value) {
        value = Math.max(0, value);
        switch (this) {
            case ELO:
                data.setElo(value);
                break;
            case WINS:
                data.setWins(value);
                break;
            case LOSSES:
                data.setLosses(value);
                break;
            case DRAWS:
                data.setDraws(value);
                break;
            case KILLS:
                data.setKills(value);
                break;
            case DEATHS:
                data.setDeaths(value);
                break;
            case WINSTREAK:
                data.setWinstreak(value);
                break;
            case BEST_WINSTREAK:
                data.setBestWinstreak(value);
                break;
            case MATCHES:
                data.setMatches(value);
                break;
            default:
                break;
        }
        data.markDirty();
    }

    public static StatType match(String input) {
        if (input == null) return null;
        String normalized = input.trim().toLowerCase(Locale.ROOT).replace("-", "_");
        if (normalized.equals("rating")) return ELO;
        if (normalized.equals("loses")) return LOSSES;
        if (normalized.equals("streak")) return WINSTREAK;
        if (normalized.equals("beststreak") || normalized.equals("best_streak")) return BEST_WINSTREAK;
        for (StatType type : values()) {
            if (type.key.equals(normalized)) return type;
        }
        return null;
    }
}
