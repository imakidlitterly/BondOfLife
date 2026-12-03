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
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

final class HealthHud {
    private static final int RESEND_TICKS = 10;
    private static final int CLEAN_TICKS = 200;
    private final JavaPlugin plugin;
    private final BondOfLifeAbility ability;
    private final Map<UUID, State> states = new HashMap<UUID, State>();
    private BukkitTask task;
    private int tick;

    HealthHud(JavaPlugin plugin, BondOfLifeAbility ability) {
        this.plugin = plugin;
        this.ability = ability;
    }

    void start() {
        this.task = Bukkit.getScheduler().runTaskTimer((Plugin) this.plugin, this::run, 2L, 2L);
    }

    void stop() {
        if (this.task != null) {
            this.task.cancel();
        }
        this.states.clear();
    }

    private void run() {
        this.tick += 2;
        if (this.tick % CLEAN_TICKS == 0) {
            this.states.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            State s = this.states.computeIfAbsent(p.getUniqueId(), k -> new State());
            GameMode gm = p.getGameMode();
            boolean hidden = gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR || p.isDead() || p.getVehicle() instanceof LivingEntity;
            if (hidden) {
                if (s.shown) {
                    p.sendActionBar(Component.empty());
                    s.shown = false;
                    s.component = null;
                }
                continue;
            }
            AttributeInstance attr = p.getAttribute(Attribute.MAX_HEALTH);
            double max = attr == null ? 20.0 : attr.getValue();
            int maxHp = (int) Math.round(max);
            int hp = (int) Math.ceil(Math.min(p.getHealth(), max) - 1.0E-9);
            int absorb = (int) Math.ceil(p.getAbsorptionAmount() - 1.0E-9);
            int locked = (int) Math.round(this.ability.lockedHp(p));
            long key = ((long) maxHp << 48) | ((long) hp << 32) | ((long) absorb << 16) | (long) locked;
            boolean changed = s.component == null || s.key != key;
            if (!changed && this.tick - s.sent < RESEND_TICKS) {
                continue;
            }
            if (changed) {
                s.component = HeartHud.render(maxHp, hp, absorb, locked);
                s.key = key;
            }
            p.sendActionBar(s.component);
            s.sent = this.tick;
            s.shown = true;
        }
    }

    private static final class State {
        long key;
        int sent;
        boolean shown;
        Component component;
    }
}
