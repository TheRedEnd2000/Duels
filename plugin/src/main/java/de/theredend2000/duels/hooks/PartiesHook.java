package de.theredend2000.duels.hooks;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public class PartiesHook implements ExternalParties {

    private final Object api;
    private final Method getPartyPlayer;
    private final Method getPartyById;

    public PartiesHook() throws ReflectiveOperationException {
        Class<?> parties = Class.forName("com.alessiodp.parties.api.Parties");
        this.api = parties.getMethod("getApi").invoke(null);
        this.getPartyPlayer = api.getClass().getMethod("getPartyPlayer", UUID.class);
        this.getPartyById = api.getClass().getMethod("getParty", UUID.class);
        getPartyPlayer.setAccessible(true);
        getPartyById.setAccessible(true);
    }

    @Override
    public String getName() {
        return "Parties";
    }

    @Override
    public UUID getPartyId(UUID player) {
        try {
            Object partyPlayer = getPartyPlayer.invoke(api, player);
            if (partyPlayer == null) return null;
            return (UUID) call(partyPlayer, "getPartyId");
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public UUID getLeader(UUID partyId) {
        try {
            Object party = getPartyById.invoke(api, partyId);
            return party == null ? null : (UUID) call(party, "getLeader");
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public Set<UUID> getMembers(UUID partyId) {
        try {
            Object party = getPartyById.invoke(api, partyId);
            if (party == null) return Collections.emptySet();
            Object members = call(party, "getMembers");
            return members == null ? Collections.<UUID>emptySet() : new LinkedHashSet<>((Set<UUID>) members);
        } catch (Exception e) {
            return Collections.emptySet();
        }
    }

    private static Object call(Object target, String name) throws ReflectiveOperationException {
        Method method = target.getClass().getMethod(name);
        method.setAccessible(true);
        return method.invoke(target);
    }
}
