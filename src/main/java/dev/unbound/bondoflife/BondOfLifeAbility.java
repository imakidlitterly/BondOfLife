package dev.unbound.bondoflife;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class HealthHud {
    private static final int RESEND_TICKS = 10;
    private static final int CLEAN_TICKS = 200;

    private static final class State {
        long key;
        int sent;
        boolean shown;
        Component component;
    }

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
        tracker = new PackTracker();
        Bukkit.getPluginManager().registerEvents(tracker, plugin);
        for (Player p : Bukkit.getOnlinePlayers()) PackTracker.markLoaded(p);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::run, 2L, 2L);
    }

    void stop() {
        if (task != null) task.cancel();
        if (tracker != null) HandlerList.unregisterAll(tracker);
        PackTracker.clear();
        states.clear();
    }

    private void run() {
        tick += 2;
        if (tick % CLEAN_TICKS == 0) states.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
        for (Player p : Bukkit.getOnlinePlayers()) {
            State s = states.computeIfAbsent(p.getUniqueId(), id -> new State());
            GameMode gm = p.getGameMode();
            boolean skip = gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR || p.isDead()
                    || p.getVehicle() instanceof LivingEntity || !PackTracker.loaded(p);
            if (skip) {
                if (s.shown) {
                    p.sendActionBar(Component.empty());
                    s.shown = false;
                    s.component = null;
                }
                continue;
            }
            AttributeInstance maxAttr = p.getAttribute(Attribute.MAX_HEALTH);
            double max = maxAttr == null ? 20.0 : maxAttr.getValue();
            int maxHp = (int) Math.round(max);
            int hp = (int) Math.ceil(Math.min(p.getHealth(), max) - 1e-9);
            int absorb = (int) Math.ceil(p.getAbsorptionAmount() - 1e-9);
            int locked = (int) Math.round(ability.lockedHp(p));
            long key = ((long) maxHp << 48) | ((long) hp << 32) | ((long) absorb << 16) | (long) locked;
            boolean changed = s.component == null || s.key != key;
            if (!changed && tick - s.sent < RESEND_TICKS) continue;
            if (changed) {
                s.component = HeartHud.render(maxHp, hp, absorb, locked);
                s.key = key;
            }
            p.sendActionBar(s.component);
            s.sent = tick;
            s.shown = true;
        }
    }
}
