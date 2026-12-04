package dev.unbound.bondoflife;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

final class PackTracker implements Listener {

    private static final Set<UUID> LOADED = ConcurrentHashMap.newKeySet();

    private static volatile boolean requirePack = true;

    static void setRequirePack(boolean value) {
        requirePack = value;
    }

    static boolean loaded(Player player) {
        return !requirePack || LOADED.contains(player.getUniqueId());
    }

    static void markLoaded(Player player) {
        LOADED.add(player.getUniqueId());
    }

    static void clear() {
        LOADED.clear();
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED -> LOADED.add(id);
            case DECLINED, DISCARDED, FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL -> LOADED.remove(id);
            default -> { }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        LOADED.remove(event.getPlayer().getUniqueId());
    }
}
