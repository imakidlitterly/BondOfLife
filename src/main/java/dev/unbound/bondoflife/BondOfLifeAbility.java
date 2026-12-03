package dev.unbound.bondoflife;

import dev.unbound.bondoflife.FakeHearts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Enemy;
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
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

final class BondOfLifeAbility {
    private static final double RADIUS = 10.0;
    private static final int HITS_PER_HEART = 2;
    private static final int RAYS = 3;
    private static final double RAY_START = 0.25;
    private static final double RAY_END = 1.3;
    private static final double RAY_SPEED = 0.12;
    private static final int MAX_ORBS = 10;
    private static final String NAMESPACE = "bondoflife";
    private static final NamespacedKey LOCK_KEY = new NamespacedKey(NAMESPACE, "locked_hearts");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final Particle.DustOptions DUST = new Particle.DustOptions(Color.fromRGB((int)150, (int)10, (int)10), 0.5f);
    private final JavaPlugin plugin;
    private final Map<UUID, Bond> bonds = new HashMap<UUID, Bond>();
    private BukkitTask task;
    private int tickCount;
    private boolean hudOn;
    private boolean orbsOn;
    private boolean reduceMax;
    private boolean healBreaks;
    private boolean blockAbsorb;
    private boolean countMobs;
    private boolean hostileOnly;
    private double orbRadius;
    private float orbScale;
    private ItemStack fullItem;
    private ItemStack halfItem;

    BondOfLifeAbility(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private static Component c(String s) {
        return LEGACY.deserialize(s);
    }

    private static void msg(Player p, String s) {
        p.sendMessage(BondOfLifeAbility.c(s));
    }

    private static void bar(Player p, String s) {
        p.sendActionBar(BondOfLifeAbility.c(s));
    }

    private static void sound(Location l, String key, float vol, float pitch) {
        l.getWorld().playSound(l, key, vol, pitch);
    }

    private static ItemStack model(String id) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta meta = it.getItemMeta();
        meta.setItemModel(new NamespacedKey(NAMESPACE, id));
        it.setItemMeta(meta);
        return it;
    }

    void start() {
        this.hudOn = this.plugin.getConfig().getBoolean("hud.enabled", true);
        this.reduceMax = this.hudOn && this.plugin.getConfig().getBoolean("hud.reduce-max-health", true);
        this.healBreaks = this.plugin.getConfig().getBoolean("heal-breaks-bond", false);
        this.countMobs = this.plugin.getConfig().getBoolean("tier.count-mobs", true);
        this.hostileOnly = this.plugin.getConfig().getBoolean("tier.hostile-only", false);
        this.blockAbsorb = this.reduceMax && this.plugin.getConfig().getBoolean("hud.block-absorption", true);
        this.orbsOn = this.plugin.getConfig().getBoolean("orbs.enabled", false);
        this.orbRadius = this.plugin.getConfig().getDouble("orbs.radius", 1.2);
        this.orbScale = (float)this.plugin.getConfig().getDouble("orbs.scale", 0.4);
        this.fullItem = BondOfLifeAbility.model("locked_full");
        this.halfItem = BondOfLifeAbility.model("locked_half");
        Bukkit.getPluginManager().registerEvents((Listener)new Hooks(), (Plugin)this.plugin);
        this.task = Bukkit.getScheduler().runTaskTimer((Plugin)this.plugin, this::tick, 2L, 2L);
    }

    void shutdown() {
        if (this.task != null) {
            this.task.cancel();
        }
        for (Map.Entry<UUID, Bond> en : this.bonds.entrySet()) {
            this.removeOrbs(en.getValue());
            this.releaseLock(en.getKey(), en.getValue(), true);
        }
        this.bonds.clear();
    }

    void cleanup(Player p) {
        this.dropBond(p.getUniqueId());
    }

    boolean active(Player p) {
        return this.bonds.containsKey(p.getUniqueId());
    }

    private Bond dropBond(UUID id) {
        Bond b = this.bonds.remove(id);
        if (b != null) {
            this.removeOrbs(b);
            this.releaseLock(id, b, true);
        }
        return b;
    }

    boolean activate(Player p) {
        if (this.active(p)) {
            BondOfLifeAbility.msg(p, "&4&lBOND OF LIFE &8\u00bb &7Your bond is &calready active&7.");
            return false;
        }
        int count = 0;
        for (Player o : p.getWorld().getNearbyPlayers(p.getLocation(), 10.0)) {
            if (o.getGameMode() == GameMode.SPECTATOR || o.isDead()) continue;
            ++count;
        }
        if (this.countMobs) {
            Location here = p.getLocation();
            for (Entity en : p.getWorld().getNearbyEntities(here, 10.0, 10.0, 10.0)) {
                if (!(en instanceof Mob) || !en.isValid() || ((Mob)en).isDead()) continue;
                if (this.hostileOnly && !(en instanceof Enemy)) continue;
                if (en.getLocation().distanceSquared(here) > 100.0) continue;
                ++count;
            }
        }
        if (!p.getGameMode().equals((Object)GameMode.SPECTATOR) && count == 0) {
            count = 1;
        }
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
        this.bonds.put(p.getUniqueId(), b);
        BondOfLifeAbility.sound(p.getLocation(), "entity.wither.spawn", 0.6f, 1.6f);
        BondOfLifeAbility.sound(p.getLocation(), "block.beacon.activate", 1.0f, 0.6f);
        BondOfLifeAbility.msg(p, "&4&lBOND OF LIFE &8\u00bb &c" + BondOfLifeAbility.fmt(b.hearts) + " &7hearts bonded &8| &c" + BondOfLifeAbility.fmt(b.mult) + "x &7damage");
        this.syncOrbs(p, b);
        this.show(p, b);
        return true;
    }

    private void breakBond(Player p, String why) {
        Bond b = this.dropBond(p.getUniqueId());
        if (b == null) {
            return;
        }
        BondOfLifeAbility.sound(p.getLocation(), "entity.player.levelup", 0.8f, 0.6f);
        BondOfLifeAbility.sound(p.getLocation(), "block.glass.break", 1.0f, 0.7f);
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0.0, 1.2, 0.0), 8, 0.0, 0.0, 0.0, 0.02);
        BondOfLifeAbility.msg(p, "&4&lBOND OF LIFE &8\u00bb &aBroken &7(" + why + ")");
        BondOfLifeAbility.bar(p, "&4&lBOND OF LIFE &8\u00bb &aBroken");
    }

    private static String fmt(double d) {
        return d == Math.floor(d) ? String.valueOf((int)d) : String.valueOf(d);
    }

    void status(Player p) {
        Bond b = this.bonds.get(p.getUniqueId());
        BondOfLifeAbility.msg(p, "&4&lBOND OF LIFE &8\u00bb &7Bond: " + (String)(b == null ? "&cnone" : "&a" + BondOfLifeAbility.fmt(b.hearts) + "/" + BondOfLifeAbility.fmt(b.total) + " hearts, " + BondOfLifeAbility.fmt(b.mult) + "x damage, hits " + b.hits + "/2"));
    }

    private void show(Player p, Bond b) {
        if (!this.hudOn) {
            return;
        }
        double locked = b.hearts - (double)b.hits / 2.0;
        int key = (int)Math.round(locked * 2.0);
        if (b.lockKey != key) {
            b.lockKey = key;
            this.applyLock(p, b);
        }
        if (b.cache == null || b.cacheKey != key) {
            b.cache = FakeHearts.render(locked);
            b.cacheKey = key;
        }
        p.sendActionBar(b.cache);
    }

    private static void clearLock(AttributeInstance max) {
        for (AttributeModifier m : new ArrayList<AttributeModifier>(max.getModifiers())) {
            if (LOCK_KEY.equals(m.getKey())) {
                max.removeModifier(m);
            }
        }
    }

    private void applyLock(Player p, Bond b) {
        if (!this.reduceMax) {
            return;
        }
        AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
        if (max == null) {
            return;
        }
        BondOfLifeAbility.clearLock(max);
        double locked = b.hearts - (double)b.hits / 2.0;
        double room = Math.max(0.0, max.getValue() - 2.0);
        double amount = -Math.min(Math.max(0.0, locked * 2.0), room);
        double before = p.getHealth();
        if (amount < 0.0) {
            max.addTransientModifier(new AttributeModifier(LOCK_KEY, amount, AttributeModifier.Operation.ADD_NUMBER));
        }
        double after = p.getHealth();
        if (before > after) {
            b.taken += before - after;
        }
    }

    private void releaseLock(UUID id, Bond b, boolean restore) {
        Player p = Bukkit.getPlayer(id);
        if (p == null) {
            return;
        }
        AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
        if (max == null) {
            return;
        }
        BondOfLifeAbility.clearLock(max);
        if (restore && b.taken > 0.0 && !p.isDead()) {
            p.setHealth(Math.min(max.getValue(), p.getHealth() + b.taken));
        }
        b.taken = 0.0;
    }

    private ItemDisplay spawnOrb(Location at, ItemStack item) {
        return (ItemDisplay)at.getWorld().spawn(at, ItemDisplay.class, e -> {
            e.setItemStack(item);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setBillboard(Display.Billboard.CENTER);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setPersistent(false);
            e.setViewRange(0.5f);
            e.setTeleportDuration(2);
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(this.orbScale, this.orbScale, this.orbScale), new AxisAngle4f()));
        });
    }

    private void removeOrbs(Bond b) {
        for (ItemDisplay d : b.orbs) {
            if (!d.isValid()) continue;
            d.remove();
        }
        b.orbs.clear();
        b.orbKey = -1;
    }

    private void syncOrbs(Player p, Bond b) {
        if (!this.orbsOn) {
            return;
        }
        double locked = b.hearts - (double)b.hits / 2.0;
        int n = Math.min(10, Math.max(0, (int)Math.ceil(locked - 1.0E-9)));
        double frac = locked - Math.floor(locked + 1.0E-9);
        boolean half = frac > 0.25 && frac < 0.75;
        int key = n * 2 + (half ? 1 : 0);
        int before = b.orbs.size();
        b.orbs.removeIf(d -> !d.isValid());
        if (b.orbKey == key && b.orbs.size() == n && before == n) {
            return;
        }
        while (b.orbs.size() > n) {
            ItemDisplay d2 = b.orbs.remove(b.orbs.size() - 1);
            if (!d2.isValid()) continue;
            d2.remove();
        }
        while (b.orbs.size() < n) {
            b.orbs.add(this.spawnOrb(p.getLocation().add(0.0, 1.0, 0.0), this.fullItem));
        }
        for (int i = 0; i < n; ++i) {
            b.orbs.get(i).setItemStack(i == n - 1 && half ? this.halfItem : this.fullItem);
        }
        b.orbKey = key;
    }

    private void orbit(Player p, Bond b) {
        if (!this.orbsOn) {
            return;
        }
        int n = b.orbs.size();
        if (n == 0) {
            return;
        }
        Location c = p.getLocation().add(0.0, 1.0, 0.0);
        World w = c.getWorld();
        double base = (double)this.tickCount * 0.14;
        double step = Math.PI * 2 / (double)n;
        for (int i = 0; i < n; ++i) {
            ItemDisplay d = b.orbs.get(i);
            if (!d.isValid()) continue;
            double a = base + (double)i * step;
            double y = Math.sin(base * 1.7 + (double)i) * 0.15;
            d.teleport(new Location(w, c.getX() + Math.cos(a) * this.orbRadius, c.getY() + y, c.getZ() + Math.sin(a) * this.orbRadius));
        }
    }

    private void tick() {
        if (this.bonds.isEmpty()) {
            return;
        }
        boolean refresh = (++this.tickCount & 1) == 0;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Iterator<Map.Entry<UUID, Bond>> it = this.bonds.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Bond> en = it.next();
            Player p = Bukkit.getPlayer((UUID)en.getKey());
            Bond b = en.getValue();
            if (p == null || !p.isOnline() || p.isDead()) {
                this.removeOrbs(b);
                this.releaseLock(en.getKey(), b, false);
                it.remove();
                continue;
            }
            Location c = p.getLocation().add(0.0, 1.0, 0.0);
            for (int i = 0; i < 3; ++i) {
                int n = i;
                b.rayRadius[n] = b.rayRadius[n] + 0.12;
                if (b.rayRadius[i] > 1.3) {
                    b.rayRadius[i] = 0.25;
                    b.rayAngle[i] = r.nextDouble(Math.PI * 2);
                    b.rayHeight[i] = r.nextDouble(-0.7, 0.8);
                }
                double rad = b.rayRadius[i];
                Location pt = c.clone().add(Math.cos(b.rayAngle[i]) * rad, b.rayHeight[i], Math.sin(b.rayAngle[i]) * rad);
                p.getWorld().spawnParticle(Particle.DUST, pt, 1, 0.0, 0.0, 0.0, 0.0, (Object)DUST);
            }
            if (this.blockAbsorb && p.getAbsorptionAmount() > 0.0) {
                p.setAbsorptionAmount(0.0);
            }
            this.syncOrbs(p, b);
            this.orbit(p, b);
            if (!refresh) continue;
            this.show(p, b);
        }
    }

    final class Hooks
    implements Listener {
        Hooks() {
        }

        @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
        public void onHeal(EntityRegainHealthEvent e) {
            boolean natural;
            Entity entity = e.getEntity();
            if (!(entity instanceof Player)) {
                return;
            }
            Player p = (Player)entity;
            Bond b = BondOfLifeAbility.this.bonds.get(p.getUniqueId());
            if (b == null || !BondOfLifeAbility.this.healBreaks) {
                return;
            }
            e.setCancelled(true);
            EntityRegainHealthEvent.RegainReason reason = e.getRegainReason();
            boolean bl = natural = reason == EntityRegainHealthEvent.RegainReason.SATIATED || reason == EntityRegainHealthEvent.RegainReason.REGEN;
            if (natural && !BondOfLifeAbility.this.plugin.getConfig().getBoolean("natural-regen-counts", false)) {
                return;
            }
            double bondHp = b.hearts * 2.0;
            double heal = e.getAmount();
            if (heal < bondHp) {
                b.hearts = (bondHp - heal) / 2.0;
                BondOfLifeAbility.this.syncOrbs(p, b);
                BondOfLifeAbility.this.show(p, b);
                return;
            }
            double excess = heal - bondHp;
            BondOfLifeAbility.this.breakBond(p, "healed");
            if (excess > 0.0) {
                AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
                double cap = max == null ? 20.0 : max.getValue();
                p.setHealth(Math.min(cap, p.getHealth() + excess));
            }
        }

        @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
        public void onDamageBoost(EntityDamageByEntityEvent e) {
            Player a = this.attacker(e);
            if (a == null || a.equals((Object)e.getEntity())) {
                return;
            }
            Bond b = BondOfLifeAbility.this.bonds.get(a.getUniqueId());
            if (b == null) {
                return;
            }
            e.setDamage(e.getDamage() * b.mult);
        }

        @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
        public void onDamageCount(EntityDamageByEntityEvent e) {
            Player a = this.attacker(e);
            if (a == null || a.equals((Object)e.getEntity())) {
                return;
            }
            if (!(e.getEntity() instanceof LivingEntity)) {
                return;
            }
            Bond b = BondOfLifeAbility.this.bonds.get(a.getUniqueId());
            if (b == null || e.getFinalDamage() <= 0.0) {
                return;
            }
            ++b.hits;
            if (b.hits >= 2) {
                b.hits = 0;
                b.hearts -= 1.0;
                BondOfLifeAbility.sound(a.getLocation(), "block.chain.break", 0.8f, 1.2f);
                if (b.hearts <= 1.0E-9) {
                    BondOfLifeAbility.this.breakBond(a, "dealt damage");
                    return;
                }
            }
            BondOfLifeAbility.this.syncOrbs(a, b);
            BondOfLifeAbility.this.show(a, b);
        }

        @EventHandler
        public void onQuit(PlayerQuitEvent e) {
            BondOfLifeAbility.this.dropBond(e.getPlayer().getUniqueId());
        }

        private Player attacker(EntityDamageByEntityEvent e) {
            Player p;
            Projectile pr;
            ProjectileSource projectileSource;
            Entity d = e.getDamager();
            if (d instanceof Projectile && (projectileSource = (pr = (Projectile)d).getShooter()) instanceof Entity) {
                Entity s;
                d = s = (Entity)projectileSource;
            }
            return d instanceof Player ? (p = (Player)d) : null;
        }
    }

    private static final class Bond {
        double hearts;
        double total;
        double mult;
        int hits;
        int orbKey = -1;
        int cacheKey = Integer.MIN_VALUE;
        int lockKey = Integer.MIN_VALUE;
        double taken;
        Component cache;
        final List<ItemDisplay> orbs = new ArrayList<ItemDisplay>();
        final double[] rayAngle = new double[3];
        final double[] rayHeight = new double[3];
        final double[] rayRadius = new double[3];

        Bond() {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int i = 0; i < 3; ++i) {
                this.rayAngle[i] = r.nextDouble(Math.PI * 2);
                this.rayHeight[i] = r.nextDouble(-0.7, 0.8);
                this.rayRadius[i] = 0.25 + r.nextDouble() * 1.05;
            }
        }
    }
}
