package dev.unbound.bondoflife;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

final class HealthHud {

    private static final int RESEND_TICKS = 10;
    private static final int CLEAN_TICKS = 200;

    private final JavaPlugin plugin;
    private final BondOfLifeAbility ability;
    private final Map<UUID, State> states = new HashMap<>();

    private PackTracker tracker;
    private BukkitTask task;
    private int tick;

    HealthHud(JavaPlugin plugin, BondOfLifeAbility ability) {
        this.plugin = plugin;
        this.ability = ability;
    }

    void start() {
        PackTracker.setRequirePack(plugin.getConfig().getBoolean("hud.require-pack", true));

        tracker = new PackTracker();
        Bukkit.getPluginManager().registerEvents(tracker, plugin);
        for (Player p : Bukkit.getOnlinePlayers()) {
            PackTracker.markLoaded(p);
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::run, 2L, 2L);
    }

    void stop() {
        if (task != null) {
            task.cancel();
        }
        if (tracker != null) {
            org.bukkit.event.HandlerList.unregisterAll(tracker);
        }
        PackTracker.clear();
        states.clear();
    }

    private void run() {
        tick += 2;
        if (tick % CLEAN_TICKS == 0) {
            states.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            State state = states.computeIfAbsent(player.getUniqueId(), id -> new State());

            GameMode mode = player.getGameMode();
            boolean hidden = mode == GameMode.CREATIVE
                    || mode == GameMode.SPECTATOR
                    || player.isDead()
                    || player.getVehicle() instanceof LivingEntity
                    || !PackTracker.loaded(player);

            if (hidden) {
                if (state.shown) {
                    player.sendActionBar(Component.empty());
                    state.shown = false;
                    state.component = null;
                }
                continue;
            }

            AttributeInstance attr = player.getAttribute(Attribute.MAX_HEALTH);
            double maxHealth = attr == null ? 20.0 : attr.getValue();

            int max = (int) Math.round(maxHealth);
            int health = (int) Math.ceil(Math.min(player.getHealth(), maxHealth) - 1.0E-9);
            int absorption = (int) Math.ceil(player.getAbsorptionAmount() - 1.0E-9);
            int locked = (int) Math.round(ability.lockedHp(player));

            long key = ((long) max << 48) | ((long) health << 32) | ((long) absorption << 16) | (long) locked;

            boolean changed = state.component == null || state.key != key;
            if (!changed && tick - state.sent < RESEND_TICKS) {
                continue;
            }
            if (changed) {
                state.component = HeartHud.render(max, health, absorption, locked);
                state.key = key;
            }

            player.sendActionBar(state.component);
            state.sent = tick;
            state.shown = true;
        }
    }

    private static final class State {
        long key;
        int sent;
        boolean shown;
        Component component;
    }
}
