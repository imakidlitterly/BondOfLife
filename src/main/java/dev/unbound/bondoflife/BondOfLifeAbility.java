package dev.unbound.bondoflife;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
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
    private static final int RAYS = 3;
    private static final double RAY_START = 0.25;
    private static final double RAY_END = 1.3;
    private static final double RAY_SPEED = 0.12;
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("bondoflife-pack".getBytes(StandardCharsets.UTF_8));
    private static final Particle.DustOptions DUST = new Particle.DustOptions(Color.fromRGB(150, 10, 10), 0.5f);

    private static final class Bond {
        double hearts;
        double total;
        double mult;
        int hits;
        int cacheKey = Integer.MIN_VALUE;
        Component cache;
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
    private final Set<UUID> packLoaded = new HashSet<>();
    private final Map<UUID, String> sentUrl = new HashMap<>();
    private PackHost host;
    private BukkitTask task;
    private int tickCount;

    BondOfLifeAbility(JavaPlugin plugin) { this.plugin = plugin; }

    private static Component c(String s) { return LEGACY.deserialize(s); }

    private static void msg(Player p, String s) { p.sendMessage(c(s)); }

    private static void bar(Player p, String s) { p.sendActionBar(c(s)); }

    private static void sound(Location l, String key, float vol, float pitch) {
        l.getWorld().playSound(l, key, vol, pitch);
    }

    void start() {
        PackHost h = new PackHost(plugin);
        host = h.start() ? h : null;
        Bukkit.getPluginManager().registerEvents(new Hooks(), plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 2L, 2L);
    }

    void shutdown() {
        if (task != null) task.cancel();
        if (host != null) host.stop();
        bonds.clear();
        packLoaded.clear();
        sentUrl.clear();
    }

    void cleanup(Player p) { bonds.remove(p.getUniqueId()); }

    boolean active(Player p) { return bonds.containsKey(p.getUniqueId()); }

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
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 1.2, 0), 8, 0, 0, 0, 0.02);
        msg(p, "&4&lBOND OF LIFE &8» &aBroken &7(" + why + ")");
        bar(p, "&4&lBOND OF LIFE &8» &aBroken");
    }

    private static String fmt(double d) {
        return d == Math.floor(d) ? String.valueOf((int) d) : String.valueOf(d);
    }

    private boolean fakeHeartsEnabled() {
        return plugin.getConfig().getBoolean("fake-hearts", true);
    }

    private boolean usingOurPack() {
        String url = plugin.getConfig().getString("resource-pack.url", "");
        return host != null || (url != null && !url.isBlank());
    }

    void resendPack(Player p) {
        if (!usingOurPack()) {
            msg(p, "&4&lBOND OF LIFE &8» &7No resource pack is configured. Set &cresource-pack.url &7or enable the built-in host.");
            return;
        }
        packLoaded.remove(p.getUniqueId());
        sendPack(p);
        msg(p, "&4&lBOND OF LIFE &8» &7Sending the resource pack...");
    }

    private void sendPack(Player p) {
        FileConfiguration cfg = plugin.getConfig();
        String url = cfg.getString("resource-pack.url", "");
        byte[] hash;
        if (url != null && !url.isBlank()) {
            url = url.trim();
            hash = hex(cfg.getString("resource-pack.sha1", ""));
        } else if (host != null) {
            url = host.url(p);
            hash = host.sha1();
        } else {
            return;
        }
        sentUrl.put(p.getUniqueId(), url);
        p.setResourcePack(PACK_ID, url, hash, (Component) null, cfg.getBoolean("resource-pack.force", false));
    }

    private static byte[] hex(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.length() != 40) return null;
        byte[] out = new byte[20];
        try {
            for (int i = 0; i < 20; i++) out[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        } catch (NumberFormatException e) {
            return null;
        }
        return out;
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
        boolean refresh = (++tickCount & 1) == 0;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Iterator<Map.Entry<UUID, Bond>> it = bonds.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Bond> en = it.next();
            Player p = Bukkit.getPlayer(en.getKey());
            if (p == null || !p.isOnline() || p.isDead()) {
                it.remove();
                continue;
            }
            Bond b = en.getValue();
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
            if (refresh) show(p, b);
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
        public void onJoin(PlayerJoinEvent e) { sendPack(e.getPlayer()); }

        @EventHandler
        public void onPackStatus(PlayerResourcePackStatusEvent e) {
            if (usingOurPack() && !PACK_ID.equals(e.getID())) return;
            Player p = e.getPlayer();
            UUID id = p.getUniqueId();
            switch (e.getStatus()) {
                case SUCCESSFULLY_LOADED -> {
                    packLoaded.add(id);
                    Bond b = bonds.get(id);
                    if (b != null) show(p, b);
                }
                case DECLINED, DISCARDED -> packLoaded.remove(id);
                case FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL -> {
                    packLoaded.remove(id);
                    plugin.getLogger().warning(p.getName() + " could not load the resource pack (" + e.getStatus()
                            + ") from " + sentUrl.getOrDefault(id, "?")
                            + (host != null ? " - check that port " + host.port() + " is open to players." : ""));
                }
                default -> { }
            }
        }

        @EventHandler
        public void onQuit(PlayerQuitEvent e) {
            UUID id = e.getPlayer().getUniqueId();
            bonds.remove(id);
            packLoaded.remove(id);
            sentUrl.remove(id);
        }

        private Player attacker(EntityDamageByEntityEvent e) {
            Entity d = e.getDamager();
            if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) d = s;
            return d instanceof Player p ? p : null;
        }
    }
}
