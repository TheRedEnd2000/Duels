package de.theredend2000.duels.match;

public enum MatchType {
    UNRANKED("unranked", false, false, true),
    RANKED("ranked", true, false, true),
    DUEL("duel", false, false, true),
    PARTY_QUEUE("party-queue", false, true, false),
    PARTY_DUEL("party-duel", false, true, false),
    PARTY_SPLIT("party-split", false, true, false);

    private final String key;
    private final boolean ranked;
    private final boolean party;
    private final boolean rematchAllowed;

    MatchType(String key, boolean ranked, boolean party, boolean rematchAllowed) {
        this.key = key;
        this.ranked = ranked;
        this.party = party;
        this.rematchAllowed = rematchAllowed;
    }

    public String getKey() {
        return key;
    }

    public boolean isRanked() {
        return ranked;
    }

    public boolean isParty() {
        return party;
    }

    public boolean isRematchAllowed() {
        return rematchAllowed;
    }
}
