package de.theredend2000.duels.hooks;

import java.util.Set;
import java.util.UUID;

public interface ExternalParties {

    String getName();

    UUID getPartyId(UUID player);

    UUID getLeader(UUID partyId);

    Set<UUID> getMembers(UUID partyId);
}
