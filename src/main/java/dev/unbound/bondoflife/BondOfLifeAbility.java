package dev.unbound.bondoflife;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

final class BondOfLifeAbility {
    private static final double RADIUS = 10.0;
    private static final int HITS_PER_HEART = 2;
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("bondoflife-pack".getBytes(StandardCharsets.UTF_8));
    private static final Particle.DustOptions DUST = new Particle.DustOptions(Color.fromRGB(150, 10, 10), 0.6f);

    private static final class Bond {
        double hearts;
        double total;
        double mult;
        int hits;
        double phase;
        int cacheKey = Integer.MIN_VALUE;
        Component cache;
    }

    private final JavaPlugin plugin;
    private final Map<UUID, Bond> bonds = new HashMap<>();
    private final Set<UUID> packLoaded = new HashSet<>();
    private BukkitTask task;

    BondOfLifeAbility(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private static Component c(String s) {
        return LEGACY.deserialize(s);
    }

    private static void msg(Player p, String s) {
        p.sendMessage(c(s));
    }

    private static void bar(Player p, String s) {
        p.sendActionBar(c(s));
    }

    private static void sound(Location l, String key, float vol, float pitch) {
        World world = l.getWorld();
        if (world != null) {
            world.playSound(l, key, vol, pitch);
        }
    }

    void start() {
        Bukkit.getPluginManager().registerEvents(new Hooks(), plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 4L, 4L);
    }

    void shutdown() {
        if (task != null) task.cancel();
        bonds.clear();
        packLoaded.clear();
    }

    void cleanup(Player p) {
        bonds.remove(p.getUniqueId());
    }

    boolean active(Player p) {
        return bonds.containsKey(p.getUniqueId());
    }

    boolean activate(Player p) {
        if (active(p)) {
            msg(p, "&4&lBOND OF LIFE &8» &7Your bond is &calready active&7.");
            return false;
        }
        int count = 0;
        for (Player o : p.getWorld().getNearbyPlayers(p.getLocation(), RADIUS)) {
            if (o.getGameMode() != GameMode.SPECTATOR && !o.isDead()) count++;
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
        show(p, b);
        return true;
    }

    private void breakBond(Player p, String why) {
        Bond b = bonds.remove(p.getUniqueId());
        if (b == null) return;
        sound(p.getLocation(), "entity.player.levelup", 0.8f, 0.6f);
        sound(p.getLocation(), "block.glass.break", 1f, 0.7f);
        World world = p.getWorld();
        if (world != null) {
            world.spawnParticle(Particle.HEART, p.getLocation().add(0, 1.2, 0), 8, 0, 0, 0, 0.02);
        }
        msg(p, "&4&lBOND OF LIFE &8» &aBroken &7(" + why + ")");
        bar(p, "&4&lBOND OF LIFE &8» &aBroken");
    }

    private static String fmt(double d) {
        return d == Math.floor(d) ? String.valueOf((int) d) : String.valueOf(d);
    }

    private boolean fakeHeartsEnabled() {
        return plugin.getConfig().getBoolean("fake-hearts", true);
    }

    private void showFake(Player p, Bond b) {
        double locked = b.hearts - b.hits / (double) HITS_PER_HEART;
        int key = (int) Math.round(locked * 2);
        if (b.cache == null || b.cacheKey != key) {
            b.cache = FakeHearts.render(locked);
            b.cacheKey = key;
        }
        p.sendActionBar(b.cache);
    }

    private void sendPack(Player p) {
        FileConfiguration cfg = plugin.getConfig();
        String url = cfg.getString("resource-pack.url", "");
        if (url == null || url.isBlank()) return;
        p.setResourcePack(
                PACK_ID,
                url.trim(),
                hex(cfg.getString("resource-pack.sha1", "")),
                (Component) null,
                cfg.getBoolean("resource-pack.force", false)
        );
    }

    private static byte[] hex(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.length() != 40) return null;
        byte[] out = new byte[20];
        try {
            for (int i = 0; i < 20; i++) {
                out[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return out;
    }

    private void show(Player p, Bond b) {
        if (fakeHeartsEnabled() && packLoaded.contains(p.getUniqueId())) {
            showFake(p, b);
            return;
        }
        int locked = (int) Math.ceil(b.hearts - 1e-9);
        StringBuilder sb = new StringBuilder("&4&lBOND OF LIFE &8» &8");
        for (int i = 0; i < Math.min(locked, 10); i++) sb.append("♥");
        sb.append(" &c").append(fmt(b.hearts)).append("&7/").append(fmt(b.total)).append(" &8| &c")
                .append(fmt(b.mult)).append("x &8| &7hits &c").append(b.hits).append("&7/").append(HITS_PER_HEART);
        bar(p, sb.toString());
    }

    private void tick() {
        if (bonds.isEmpty()) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Iterator> it = bonds.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Bond> en = it.next();
            Player p = Bukkit.getPlayer(en.getKey());
            if (p == null || !p.isOnline() || p.isDead()) {
                it.remove();
                continue;
            }
            World world = p.getWorld();
            if (world == null) continue;
            Bond b = en.getValue();
            b.phase += 0.35;
            if (b.phase > 1.0) b.phase -= 1.0;
            Location center = p.getLocation().add(0, 1, 0);
            for (int i = 0; i < 3; i++) {
                double a = r.nextDouble(Math.PI * 2);
                double rad = 0.35 + b.phase * 0.9;
                double y = r.nextDouble(-0.8, 0.8);
                Location pt = center.clone().add(Math.cos(a) * rad, y, Math.sin(a) * rad);
                world.spawnParticle(Particle.DUST, pt, 1, 0, 0, 0, 0, DUST);
            }
            show(p, b);
        }
    }

    final class Hooks implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHeal(EntityRegainHealthEvent e) {
            if (!(e.getEntity() instanceof Player p)) return;
            Bond b = bonds.get(p.getUniqueId());
            if (b == null) return;
            e.setCancelled(true);
            double bondHp = b.hearts * 2.0;
            double heal = e.getAmount();
            if (heal < bondHp) {
                b.hearts = (bondHp - heal) / 2.0;
                show(p, b);
                return;
            }
            double excess = heal - bondHp;
            breakBond(p, "healed");
            if (excess > 0) {
                AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
                double cap = max == null ? 20.0 : max.getValue();
                p.setHealth(Math.min(cap, p.getHealth() + excess));
            }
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
            }
            show(a, b);
        }

        @EventHandler
        public void onJoin(PlayerJoinEvent e) {
            sendPack(e.getPlayer());
        }

        @EventHandler
        public void onPackStatus(PlayerResourcePackStatusEvent e) {
            String url = plugin.getConfig().getString("resource-pack.url", "");
            boolean ours = url != null && !url.isBlank();
            if (ours && !PACK_ID.equals(e.getID())) return;
            UUID id = e.getPlayer().getUniqueId();
            switch (e.getStatus()) {
                case SUCCESSFULLY_LOADED -> packLoaded.add(id);
                case DECLINED, FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL, DISCARDED -> packLoaded.remove(id);
                default -> { }
            }
        }

        @EventHandler
        public void onQuit(PlayerQuitEvent e) {
            UUID id = e.getPlayer().getUniqueId();
            bonds.remove(id);
            packLoaded.remove(id);
        }

        private Player attacker(EntityDamageByEntityEvent e) {
            Entity d = e.getDamager();
            if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) d = s;
            return d instanceof Player p ? p : null;
        }
    }
}
