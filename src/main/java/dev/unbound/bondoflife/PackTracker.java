package dev.unbound.bondoflife;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class PackTracker implements Listener {
    private static final Set<UUID> LOADED = ConcurrentHashMap.newKeySet();

    static boolean loaded(Player p) {
        return LOADED.contains(p.getUniqueId());
    }

    static void markLoaded(Player p) {
        LOADED.add(p.getUniqueId());
    }

    static void clear() {
        LOADED.clear();
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        switch (e.getStatus()) {
            case SUCCESSFULLY_LOADED -> LOADED.add(id);
            case DECLINED, DISCARDED, FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL -> LOADED.remove(id);
            default -> { }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        LOADED.remove(e.getPlayer().getUniqueId());
    }
}
