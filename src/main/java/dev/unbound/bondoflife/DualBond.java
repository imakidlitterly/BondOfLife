package dev.unbound.bondoflife;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

final class DualBond {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final Particle.DustOptions PURPLE = new Particle.DustOptions(Color.fromRGB(165, 60, 225), 1.4f);
    private static final Particle.DustOptions PURPLE_DARK = new Particle.DustOptions(Color.fromRGB(95, 20, 150), 1.0f);
    private static final int AOE_STEPS = 12;
    private final JavaPlugin plugin;
    private final BondOfLifeAbility ability;
    private final Map<UUID, State> states = new HashMap<UUID, State>();
    private BukkitTask task;
    private boolean own;
    private long mode1Millis;
    private int maxHearts;
    private int minDashHearts;
    private int dashTicks;
    private double dashSpeed;
    private long chargeMillis;
    private long readyMillis;
    private double aoeRadius;
    private double aoeHearts;
    private double strongHit;

    DualBond(JavaPlugin plugin, BondOfLifeAbility ability) {
        this.plugin = plugin;
        this.ability = ability;
    }

    private static Component c(String s) {
        return LEGACY.deserialize(s);
    }

    private static void msg(Player p, String s) {
        p.sendMessage(DualBond.c("&5&lDUAL BOND &8» " + s));
    }

    private static void sound(Location l, String key, float vol, float pitch) {
        l.getWorld().playSound(l, key, vol, pitch);
    }

    void start() {
        var cfg = this.plugin.getConfig();
        this.mode1Millis = (long) (cfg.getDouble("dual.mode1.duration-seconds", 25.0) * 1000.0);
        this.maxHearts = cfg.getInt("dual.mode1.max-hearts", 5);
        this.minDashHearts = cfg.getInt("dual.mode1.min-hearts-to-dash", 2);
        this.dashTicks = cfg.getInt("dual.mode1.dash-ticks", 6);
        this.dashSpeed = cfg.getDouble("dual.mode1.dash-speed", 1.4);
        this.strongHit = cfg.getDouble("dual.mode1.strong-hit-charge", 0.9);
        this.chargeMillis = (long) (cfg.getDouble("dual.mode2.charge-seconds", 5.0) * 1000.0);
        this.readyMillis = (long) (cfg.getDouble("dual.mode2.ready-seconds", 15.0) * 1000.0);
        this.aoeRadius = cfg.getDouble("dual.mode2.radius", 8.0);
        this.aoeHearts = cfg.getDouble("dual.mode2.damage-hearts", 7.0);
        Bukkit.getPluginManager().registerEvents((Listener) new Hooks(), (Plugin) this.plugin);
        this.task = Bukkit.getScheduler().runTaskTimer((Plugin) this.plugin, this::tick, 4L, 4L);
    }

    void shutdown() {
        if (this.task != null) {
            this.task.cancel();
        }
        this.states.clear();
    }

    boolean active(Player p) {
        return this.states.containsKey(p.getUniqueId());
    }

    double lockedHp(Player p) {
        State s = this.states.get(p.getUniqueId());
        if (s == null) {
            return 0.0;
        }
        if (s.mode == 1) {
            return s.hearts * 2.0;
        }
        AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
        return max == null ? 20.0 : max.getValue();
    }

    boolean activate(Player p, int mode) {
        if (this.ability.active(p)) {
            DualBond.msg(p, "&7Your normal bond is &calready active&7.");
            return false;
        }
        if (this.active(p)) {
            DualBond.msg(p, "&7Your dual bond is &calready active&7.");
            return false;
        }
        long now = System.currentTimeMillis();
        State s = new State();
        s.mode = mode;
        if (mode == 1) {
            s.endAt = now + this.mode1Millis;
            DualBond.msg(p, "&dMode 1 &7active for &d" + this.mode1Millis / 1000L + "s&7. Land strong hits to bond hearts, then &d/bond dash&7.");
        } else {
            s.chargeEnd = now + this.chargeMillis;
            s.endAt = s.chargeEnd + this.readyMillis;
            DualBond.msg(p, "&dMode 2 &7active. All hearts bonded. Charging for &d" + this.chargeMillis / 1000L + "s&7, then &d/bond dash&7 for the AoE.");
        }
        this.states.put(p.getUniqueId(), s);
        DualBond.sound(p.getLocation(), "entity.wither.spawn", 0.6f, 1.6f);
        DualBond.sound(p.getLocation(), "block.beacon.activate", 1.0f, 0.6f);
        return true;
    }

    boolean dash(Player p) {
        State s = this.states.get(p.getUniqueId());
        if (s == null) {
            DualBond.msg(p, "&7You have no dual bond active.");
            return false;
        }
        if (s.mode == 1) {
            if (s.hearts < this.minDashHearts) {
                DualBond.msg(p, "&7You need at least &d" + this.minDashHearts + " &7bonded hearts to dash.");
                return false;
            }
            this.doDash(p, s);
            return true;
        }
        long now = System.currentTimeMillis();
        if (now < s.chargeEnd) {
            DualBond.msg(p, "&7Still charging: &d" + ((s.chargeEnd - now) / 1000L + 1L) + "s &7left.");
            return false;
        }
        this.doAoe(p);
        return true;
    }

    void cleanup(Player p) {
        this.states.remove(p.getUniqueId());
    }

    private double dashHearts(int n) {
        double def = n <= 2 ? 1.0 : n == 3 ? 1.5 : n == 4 ? 2.0 : 3.5;
        return this.plugin.getConfig().getDouble("dual.mode1.dash-damage." + n, def);
    }

    private void tick() {
        if (this.states.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, State>> it = this.states.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, State> en = it.next();
            Player p = Bukkit.getPlayer(en.getKey());
            State s = en.getValue();
            if (p == null || !p.isOnline() || p.isDead()) {
                it.remove();
                continue;
            }
            if (s.mode == 2 && !s.readyShown && now >= s.chargeEnd) {
                s.readyShown = true;
                DualBond.msg(p, "&dAoE ready. &7Use &d/bond dash&7.");
                DualBond.sound(p.getLocation(), "block.beacon.power_select", 1.0f, 1.2f);
            }
            if (now >= s.endAt) {
                it.remove();
                DualBond.msg(p, "&7Your dual bond has &aended&7.");
                DualBond.sound(p.getLocation(), "block.glass.break", 0.8f, 0.7f);
            }
        }
    }

    private void hurt(Player source, LivingEntity target, double amount) {
        this.own = true;
        try {
            target.damage(amount, (Entity) source);
        } finally {
            this.own = false;
        }
    }

    private boolean hittable(Player source, Entity e) {
        if (!(e instanceof LivingEntity) || e instanceof ArmorStand || e.equals(source)) {
            return false;
        }
        if (e instanceof Player && ((Player) e).getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        return !e.isDead();
    }

    private void doDash(Player p, State s) {
        int n = Math.min(s.hearts, this.maxHearts);
        double damage = this.dashHearts(n) * 2.0;
        s.hearts = 0;
        Vector flat = p.getLocation().getDirection().setY(0.0);
        if (flat.lengthSquared() < 1.0E-6) {
            flat = new Vector(0.0, 0.0, 1.0);
        }
        Vector dir = flat.normalize();
        Vector vel = dir.clone().multiply(this.dashSpeed).setY(0.12);
        Set<UUID> hit = new HashSet<UUID>();
        DualBond.sound(p.getLocation(), "entity.ender_dragon.flap", 1.0f, 1.4f);
        DualBond.sound(p.getLocation(), "entity.player.attack.sweep", 1.0f, 0.6f);
        int ticks = this.dashTicks;
        new BukkitRunnable() {
            int t;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || this.t >= ticks) {
                    this.cancel();
                    return;
                }
                p.setVelocity(vel);
                Location loc = p.getLocation();
                DualBond.this.trail(loc);
                DualBond.this.breakWebs(loc);
                DualBond.this.breakWebs(loc.clone().add(dir.clone().multiply(1.5)));
                for (Entity e : p.getNearbyEntities(1.6, 1.4, 1.6)) {
                    if (DualBond.this.hittable(p, e) && hit.add(e.getUniqueId())) {
                        DualBond.this.hurt(p, (LivingEntity) e, damage);
                    }
                }
                ++this.t;
            }
        }.runTaskTimer((Plugin) this.plugin, 0L, 1L);
    }

    private void trail(Location loc) {
        World w = loc.getWorld();
        w.spawnParticle(Particle.DUST, loc.clone().add(0.0, 1.0, 0.0), 14, 0.35, 0.55, 0.35, 0.0, PURPLE);
        w.spawnParticle(Particle.DUST, loc.clone().add(0.0, 0.6, 0.0), 8, 0.3, 0.4, 0.3, 0.0, PURPLE_DARK);
    }

    private void breakWebs(Location center) {
        World w = center.getWorld();
        for (int dx = -1; dx <= 1; ++dx) {
            for (int dy = 0; dy <= 2; ++dy) {
                for (int dz = -1; dz <= 1; ++dz) {
                    Block b = w.getBlockAt(center.getBlockX() + dx, center.getBlockY() + dy, center.getBlockZ() + dz);
                    if (b.getType() == Material.COBWEB) {
                        b.breakNaturally(new ItemStack(Material.IRON_SWORD));
                    }
                }
            }
        }
    }

    private void doAoe(Player p) {
        this.states.remove(p.getUniqueId());
        double damage = this.aoeHearts * 2.0;
        Location center = p.getLocation().clone();
        World w = center.getWorld();
        Set<UUID> hit = new HashSet<UUID>();
        double radiusMax = this.aoeRadius;
        DualBond.sound(center, "entity.wither.break_block", 1.0f, 0.6f);
        DualBond.sound(center, "entity.generic.explode", 0.8f, 0.7f);
        new BukkitRunnable() {
            int t;

            @Override
            public void run() {
                ++this.t;
                double radius = radiusMax * (double) this.t / (double) AOE_STEPS;
                int points = Math.max(24, (int) (radius * 12.0));
                for (int i = 0; i < points; ++i) {
                    double a = Math.PI * 2.0 * (double) i / (double) points;
                    double x = center.getX() + Math.cos(a) * radius;
                    double z = center.getZ() + Math.sin(a) * radius;
                    w.spawnParticle(Particle.DUST, new Location(w, x, center.getY() + 0.2, z), 1, 0.0, 0.0, 0.0, 0.0, PURPLE);
                    w.spawnParticle(Particle.DUST, new Location(w, x, center.getY() + 0.7, z), 1, 0.0, 0.1, 0.0, 0.0, PURPLE_DARK);
                }
                for (Entity e : w.getNearbyEntities(center, radius, 3.0, radius)) {
                    if (!DualBond.this.hittable(p, e) || hit.contains(e.getUniqueId())) {
                        continue;
                    }
                    double dx = e.getLocation().getX() - center.getX();
                    double dz = e.getLocation().getZ() - center.getZ();
                    if (dx * dx + dz * dz > radius * radius) {
                        continue;
                    }
                    hit.add(e.getUniqueId());
                    DualBond.this.hurt(p, (LivingEntity) e, damage);
                }
                if (this.t >= AOE_STEPS) {
                    this.cancel();
                }
            }
        }.runTaskTimer((Plugin) this.plugin, 0L, 1L);
    }

    private static final class State {
        int mode;
        int hearts;
        long endAt;
        long chargeEnd;
        boolean readyShown;
    }

    final class Hooks
    implements Listener {
        Hooks() {
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            if (DualBond.this.own || !(e.getDamager() instanceof Player)) {
                return;
            }
            Player p = (Player) e.getDamager();
            State s = DualBond.this.states.get(p.getUniqueId());
            if (s == null || s.mode != 1 || s.hearts >= DualBond.this.maxHearts) {
                return;
            }
            if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
                return;
            }
            if (!(e.getEntity() instanceof LivingEntity) || e.getEntity() instanceof ArmorStand) {
                return;
            }
            if (e.getFinalDamage() <= 0.0 || (double) p.getAttackCooldown() < DualBond.this.strongHit) {
                return;
            }
            ++s.hearts;
            DualBond.sound(p.getLocation(), "block.chain.break", 0.8f, 0.8f + 0.1f * (float) s.hearts);
        }

        @EventHandler
        public void onQuit(PlayerQuitEvent e) {
            DualBond.this.states.remove(e.getPlayer().getUniqueId());
        }
    }
}
