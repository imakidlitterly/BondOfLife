package dev.unbound.bondoflife;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

final class BondOfLifeAbility {
    private static final double RADIUS = 10.0;
    private static final int HITS_PER_HEART = 2;
    private static final int RAYS = 3;
    private static final double RAY_START = 0.25;
    private static final double RAY_END = 1.3;
    private static final double RAY_SPEED = 0.12;
    private static final int MAX_ORBS = 10;
    private static final String NAMESPACE = "bondoflife";
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final Particle.DustOptions DUST = new Particle.DustOptions(Color.fromRGB(150, 10, 10), 0.5f);

    private static final class Bond {
        double hearts;
        double total;
        double mult;
        int hits;
        int orbKey = -1;
        final List<ItemDisplay> orbs = new ArrayList<>();
        final double[] rayAngle = new double[RAYS];
        final double[] rayHeight = new double[RAYS];
        final double[] rayRadius = new double[RAYS];

        Bond() {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int i = 0; i < RAYS; i++) {
                rayAngle[i] = r.nextDouble(Math.PI * 2);
                rayHeight[i] = r.nextDouble(-0.7, 0.8);
                rayRadius[i] = RAY_START + r.nextDouble() * (RAY_END - RAY_START);
            }
        }
    }

    private final JavaPlugin plugin;
    private final Map<UUID, Bond> bonds = new HashMap<>();
    private BukkitTask task;
    private int tickCount;
    private boolean hudOn;
    private HealthHud hud;
    private boolean orbsOn;
    private boolean countMobs;
    private boolean hostileOnly;
    private double orbRadius;
    private float orbScale;
    private ItemStack fullItem;
    private ItemStack halfItem;

    BondOfLifeAbility(JavaPlugin plugin) { this.plugin = plugin; }

    private static Component c(String s) { return LEGACY.deserialize(s); }

    private static void msg(Player p, String s) { p.sendMessage(c(s)); }

    private static void bar(Player p, String s) { p.sendActionBar(c(s)); }

    private static void sound(Location l, String key, float vol, float pitch) {
        l.getWorld().playSound(l, key, vol, pitch);
    }

    private static ItemStack model(String name) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey(NAMESPACE, name));
        item.setItemMeta(meta);
        return item;
    }

    private static double tierMult(double hearts) {
        if (hearts <= 3.0 + 1e-9) return 1.5;
        if (hearts <= 6.5 + 1e-9) return 2.0;
        return 3.0;
    }

    void start() {
        hudOn = plugin.getConfig().getBoolean("hud.enabled", true);
        countMobs = plugin.getConfig().getBoolean("tier.count-mobs", true);
        hostileOnly = plugin.getConfig().getBoolean("tier.hostile-only", false);
        orbsOn = plugin.getConfig().getBoolean("orbs.enabled", false);
        orbRadius = plugin.getConfig().getDouble("orbs.radius", 1.2);
        orbScale = (float) plugin.getConfig().getDouble("orbs.scale", 0.4);
        fullItem = model("locked_full");
        halfItem = model("locked_half");
        Bukkit.getPluginManager().registerEvents(new Hooks(), plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 2L, 2L);
        if (hudOn) {
            hud = new HealthHud(plugin, this);
            hud.start();
        }
    }

    void shutdown() {
        if (task != null) task.cancel();
        if (hud != null) hud.stop();
        for (Bond b : bonds.values()) removeOrbs(b);
        bonds.clear();
    }

    void cleanup(Player p) { dropBond(p.getUniqueId()); }

    boolean active(Player p) { return bonds.containsKey(p.getUniqueId()); }

    private Bond dropBond(UUID id) {
        Bond b = bonds.remove(id);
        if (b != null) removeOrbs(b);
        return b;
    }

    boolean activate(Player p) {
        if (active(p)) {
            msg(p, "&4&lBOND OF LIFE &8» &7Your bond is &calready active&7.");
            return false;
        }
        int count = 0;
        for (Player o : p.getWorld().getNearbyPlayers(p.getLocation(), RADIUS)) {
            if (o.getGameMode() == GameMode.SPECTATOR || o.isDead()) continue;
            count++;
        }
        if (countMobs) {
            Location loc = p.getLocation();
            for (Entity e : p.getWorld().getNearbyEntities(loc, 10, 10, 10)) {
                if (!(e instanceof Mob m) || !e.isValid() || m.isDead()) continue;
                if (hostileOnly && !(e instanceof Enemy)) continue;
                if (e.getLocation().distanceSquared(loc) > 100.0) continue;
                count++;
            }
        }
        if (!p.getGameMode().equals(GameMode.SPECTATOR) && count == 0) count = 1;

        Bond b = new Bond();
        if (count <= 1) {
            b.hearts = 3.0;
            b.mult = 1.5;
        } else if (count <= 6) {
            b.hearts = 6.5;
            b.mult = 2.0;
        } else {
            b.hearts = 10.0;
            b.mult = 3.0;
        }
        b.total = b.hearts;
        bonds.put(p.getUniqueId(), b);

        sound(p.getLocation(), "entity.wither.spawn", 0.6f, 1.6f);
        sound(p.getLocation(), "block.beacon.activate", 1f, 0.6f);
        msg(p, "&4&lBOND OF LIFE &8» &c" + fmt(b.hearts) + " &7hearts bonded &8| &c" + fmt(b.mult) + "x &7damage");
        syncOrbs(p, b);
        return true;
    }

    private void breakBond(Player p, String why) {
        Bond b = dropBond(p.getUniqueId());
        if (b == null) return;
        sound(p.getLocation(), "entity.player.levelup", 0.8f, 0.6f);
        sound(p.getLocation(), "block.glass.break", 1f, 0.7f);
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 1.2, 0), 8, 0, 0, 0, 0.02);
        msg(p, "&4&lBOND OF LIFE &8» &aBroken &7(" + why + ")");
        bar(p, "&4&lBOND OF LIFE &8» &aBroken");
    }

    private static String fmt(double d) {
        return d == Math.floor(d) ? String.valueOf((int) d) : String.valueOf(d);
    }

    void status(Player p) {
        Bond b = bonds.get(p.getUniqueId());
        msg(p, "&4&lBOND OF LIFE &8» &7Bond: " + (b == null ? "&cnone"
                : "&a" + fmt(b.hearts) + "/" + fmt(b.total) + " hearts, " + fmt(b.mult) + "x damage, hits " + b.hits + "/2"));
    }

    double lockedHp(Player p) {
        Bond b = bonds.get(p.getUniqueId());
        if (b == null) return 0.0;
        return Math.max(0.0, (b.hearts - b.hits / 2.0) * 2.0);
    }

    private ItemDisplay spawnOrb(Location loc, ItemStack item) {
        return loc.getWorld().spawn(loc, ItemDisplay.class, d -> {
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBillboard(Display.Billboard.CENTER);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setPersistent(false);
            d.setViewRange(0.5f);
            d.setTeleportDuration(2);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                    new Vector3f(orbScale, orbScale, orbScale), new AxisAngle4f()));
        });
    }

    private void removeOrbs(Bond b) {
        for (ItemDisplay d : b.orbs) {
            if (d.isValid()) d.remove();
        }
        b.orbs.clear();
        b.orbKey = -1;
    }

    private void syncOrbs(Player p, Bond b) {
        if (!orbsOn) return;
        double locked = b.hearts - b.hits / 2.0;
        int count = Math.min(MAX_ORBS, Math.max(0, (int) Math.ceil(locked - 1e-9)));
        double frac = locked - Math.floor(locked + 1e-9);
        boolean half = frac > 0.25 && frac < 0.75;
        int key = count * 2 + (half ? 1 : 0);
        int before = b.orbs.size();
        b.orbs.removeIf(d -> !d.isValid());
        if (b.orbKey == key && b.orbs.size() == count && before == count) return;
        while (b.orbs.size() > count) {
            ItemDisplay d = b.orbs.remove(b.orbs.size() - 1);
            if (d.isValid()) d.remove();
        }
        while (b.orbs.size() < count) {
            b.orbs.add(spawnOrb(p.getLocation().add(0, 1, 0), fullItem));
        }
        for (int i = 0; i < count; i++) {
            b.orbs.get(i).setItemStack(i == count - 1 && half ? halfItem : fullItem);
        }
        b.orbKey = key;
    }

    private void orbit(Player p, Bond b) {
        if (!orbsOn) return;
        int n = b.orbs.size();
        if (n == 0) return;
        Location center = p.getLocation().add(0, 1, 0);
        World w = center.getWorld();
        double base = tickCount * 0.14;
        double step = Math.PI * 2 / n;
        for (int i = 0; i < n; i++) {
            ItemDisplay d = b.orbs.get(i);
            if (!d.isValid()) continue;
            double ang = base + i * step;
            double bob = Math.sin(base * 1.7 + i) * 0.15;
            d.teleport(new Location(w, center.getX() + Math.cos(ang) * orbRadius, center.getY() + bob,
                    center.getZ() + Math.sin(ang) * orbRadius));
        }
    }

    private void tick() {
        if (bonds.isEmpty()) return;
        tickCount++;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Iterator<Map.Entry<UUID, Bond>> it = bonds.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Bond> en = it.next();
            Player p = Bukkit.getPlayer(en.getKey());
            Bond b = en.getValue();
            if (p == null || !p.isOnline() || p.isDead()) {
                removeOrbs(b);
                it.remove();
                continue;
            }
            Location c = p.getLocation().add(0, 1, 0);
            for (int i = 0; i < RAYS; i++) {
                b.rayRadius[i] += RAY_SPEED;
                if (b.rayRadius[i] > RAY_END) {
                    b.rayRadius[i] = RAY_START;
                    b.rayAngle[i] = r.nextDouble(Math.PI * 2);
                    b.rayHeight[i] = r.nextDouble(-0.7, 0.8);
                }
                double rad = b.rayRadius[i];
                Location pt = c.clone().add(Math.cos(b.rayAngle[i]) * rad, b.rayHeight[i], Math.sin(b.rayAngle[i]) * rad);
                p.getWorld().spawnParticle(Particle.DUST, pt, 1, 0, 0, 0, 0, DUST);
            }
            syncOrbs(p, b);
            orbit(p, b);
        }
    }

    final class Hooks implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHeal(EntityRegainHealthEvent e) {
            if (!(e.getEntity() instanceof Player p)) return;
            Bond b = bonds.get(p.getUniqueId());
            if (b == null) return;
            AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
            double maxHp = max == null ? 20.0 : max.getValue();
            double locked = b.hearts - b.hits / 2.0;
            double allowed = Math.max(0.0, maxHp - locked * 2.0);
            double room = allowed - p.getHealth();
            if (room <= 1e-9) {
                e.setCancelled(true);
                return;
            }
            if (e.getAmount() > room) e.setAmount(room);
        }

        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onDamageBoost(EntityDamageByEntityEvent e) {
            Player a = attacker(e);
            if (a == null || a.equals(e.getEntity())) return;
            Bond b = bonds.get(a.getUniqueId());
            if (b == null) return;
            e.setDamage(e.getDamage() * b.mult);
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onDamageCount(EntityDamageByEntityEvent e) {
            Player a = attacker(e);
            if (a == null || a.equals(e.getEntity())) return;
            if (!(e.getEntity() instanceof LivingEntity)) return;
            Bond b = bonds.get(a.getUniqueId());
            if (b == null || e.getFinalDamage() <= 0) return;
            b.hits++;
            if (b.hits >= HITS_PER_HEART) {
                b.hits = 0;
                b.hearts -= 1.0;
                sound(a.getLocation(), "block.chain.break", 0.8f, 1.2f);
                if (b.hearts <= 1e-9) {
                    breakBond(a, "dealt damage");
                    return;
                }
                double next = tierMult(b.hearts);
                if (next < b.mult) {
                    b.mult = next;
                    msg(a, "&4&lBOND OF LIFE &8» &7Bond weakened to &c" + fmt(next) + "x &7damage");
                    sound(a.getLocation(), "block.chain.break", 1f, 0.6f);
                }
            }
            syncOrbs(a, b);
        }

        @EventHandler
        public void onQuit(PlayerQuitEvent e) {
            dropBond(e.getPlayer().getUniqueId());
        }

        private Player attacker(EntityDamageByEntityEvent e) {
            Entity d = e.getDamager();
            if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) d = s;
            return d instanceof Player p ? p : null;
        }
    }
}
