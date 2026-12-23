package com.krikbuzz.live.realtime;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class SessionRegistry {

    private final ConcurrentHashMap<String, Set<ClientSession>> byMatch = new ConcurrentHashMap<>();

    public void add(String matchId, ClientSession client) {
        byMatch.computeIfAbsent(matchId, k -> ConcurrentHashMap.newKeySet()).add(client);
    }

    public void remove(String matchId, ClientSession client) {
        Set<ClientSession> set = byMatch.get(matchId);
        if (set != null) {
            set.remove(client);
            if (set.isEmpty()) {
                byMatch.remove(matchId, set);
            }
        }
    }

    public Set<ClientSession> getClients(String matchId) {
        Set<ClientSession> set = byMatch.get(matchId);
        return set == null ? Collections.emptySet() : set;
    }

    public Collection<ClientSession> allClients() {
        return byMatch.values().stream()
                .flatMap(Set::stream)
                .toList();
    }
}
