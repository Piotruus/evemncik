package pl.event2026;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.GameMode;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class AbilityListener implements Listener {

    private final EventPlugin plugin;
    private final NamespacedKey markElf;
    private final NamespacedKey markChaos;
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();
    private final Map<UUID, Integer> bowShots = new HashMap<>();
    private final Random random = new Random();

    public AbilityListener(EventPlugin plugin) {
        this.plugin = plugin;
        this.markElf = new NamespacedKey(plugin, "elf_arrow");
        this.markChaos = new NamespacedKey(plugin, "chaos_snowball");
    }

    // ---------- pomocnicze ----------

    private int cfg(String path, int def) {
        return plugin.getConfig().getInt("abilities." + path, def);
    }

    private long remaining(Player p, String key) {
        Map<String, Long> map = cooldowns.get(p.getUniqueId());
        if (map == null) return 0;
        Long until = map.get(key);
        if (until == null) return 0;
        long left = until - System.currentTimeMillis();
        return left <= 0 ? 0 : (left + 999) / 1000;
    }

    private void startCooldown(Player p, String key, int seconds) {
        cooldowns.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>())
                .put(key, System.currentTimeMillis() + seconds * 1000L);
    }

    private void actionBar(Player p, String legacy) {
        p.sendActionBar(ItemManager.LEGACY.deserialize(legacy));
    }

    private boolean hasHat(Player p) {
        return "santa_hat".equals(plugin.items().idOf(p.getInventory().getHelmet()));
    }

    private void dropGift(Location loc) {
        List<String> loot = plugin.getConfig().getStringList("loot");
        if (loot.isEmpty() || loc.getWorld() == null) return;
        String[] parts = loot.get(random.nextInt(loot.size())).split(":");
        Material material = Material.matchMaterial(parts[0]);
        if (material == null) return;
        int min = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
        int max = parts.length > 2 ? Integer.parseInt(parts[2]) : min;
        int amount = min + random.nextInt(Math.max(1, max - min + 1));
        loc.getWorld().dropItemNaturally(loc, new ItemStack(material, amount));
        loc.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, loc.clone().add(0, 1, 0), 25, 0.4, 0.6, 0.4, 0.2);
        loc.getWorld().playSound(loc, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
    }

    // ---------- Miecz Lodowego Mikolaja + Luk Elfa (trafienie) ----------

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity victim)) return;

        if (e.getDamager() instanceof Player p) {
            swordHit(p, victim);
        } else if (e.getDamager() instanceof AbstractArrow arrow) {
            arrowHit(arrow, victim);
        }
    }

    private void swordHit(Player p, LivingEntity victim) {
        if (!"mikolaj_sword".equals(plugin.items().idOf(p.getInventory().getItemInMainHand()))) return;
        if (!(victim instanceof Player target)) return;

        long left = remaining(p, "sword");
        if (left > 0) {
            actionBar(p, "&cMiecz odpoczywa: &f" + left + "s");
            return;
        }
        startCooldown(p, "sword", cfg("mikolaj_sword.cooldown", 15));

        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                20 * cfg("mikolaj_sword.slow-seconds", 4), 1));
        if (!hasHat(target)) {
            target.setFreezeTicks(target.getMaxFreezeTicks());
        }
        Location at = target.getLocation().add(0, 1, 0);
        target.getWorld().spawnParticle(Particle.SNOWFLAKE, at, 40, 0.4, 0.6, 0.4, 0.03);
        target.getWorld().playSound(at, Sound.ENTITY_PLAYER_HURT_FREEZE, 1f, 1f);
        actionBar(p, "&bZamrożono gracza &f" + target.getName());
    }

    private void arrowHit(AbstractArrow arrow, LivingEntity victim) {
        if (!arrow.getPersistentDataContainer().has(markElf, PersistentDataType.BYTE)) return;
        arrow.getPersistentDataContainer().remove(markElf);

        victim.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING,
                20 * cfg("elf_bow.glow-seconds", 8), 0));
        if (arrow.getShooter() instanceof Player shooter) {
            shooter.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,
                    20 * cfg("elf_bow.speed-seconds", 5), 1));
            actionBar(shooter, "&aTrafiono zaczarowaną strzałą!");
        }
        Location at = victim.getLocation().add(0, 1, 0);
        victim.getWorld().spawnParticle(Particle.END_ROD, at, 30, 0.4, 0.6, 0.4, 0.05);
        victim.getWorld().playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.5f);
    }

    // ---------- Luk Elfa (wystrzal) ----------

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (!"elf_bow".equals(plugin.items().idOf(e.getBow()))) return;

        int shots = bowShots.merge(p.getUniqueId(), 1, Integer::sum);
        if (shots < cfg("elf_bow.shots-needed", 5)) return;
        if (remaining(p, "bow") > 0) return;

        bowShots.put(p.getUniqueId(), 0);
        startCooldown(p, "bow", cfg("elf_bow.cooldown", 25));

        Entity projectile = e.getProjectile();
        projectile.getPersistentDataContainer().set(markElf, PersistentDataType.BYTE, (byte) 1);
        actionBar(p, "&aZaczarowana strzała!");
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.2f);

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (projectile.isDead() || !projectile.isValid() || ticks++ > 200
                        || (projectile instanceof AbstractArrow a && a.isInBlock())) {
                    cancel();
                    return;
                }
                projectile.getWorld().spawnParticle(Particle.END_ROD, projectile.getLocation(), 2, 0.05, 0.05, 0.05, 0.0);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ---------- Sniezka Chaosu ----------

    @EventHandler(ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) {
        if (!(e.getEntity() instanceof Snowball ball)) return;
        if (!(ball.getShooter() instanceof Player p)) return;

        boolean chaos = "chaos_snowball".equals(plugin.items().idOf(p.getInventory().getItemInMainHand()))
                || "chaos_snowball".equals(plugin.items().idOf(p.getInventory().getItemInOffHand()));
        if (!chaos) return;

        ball.getPersistentDataContainer().set(markChaos, PersistentDataType.BYTE, (byte) 1);
        ItemStack display = plugin.items().create("chaos_snowball");
        if (display != null) {
            display.setAmount(1);
            ball.setItem(display);
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Snowball ball)) return;
        if (!ball.getPersistentDataContainer().has(markChaos, PersistentDataType.BYTE)) return;
        if (!(e.getHitEntity() instanceof Player target)) return;

        Vector dir = ball.getVelocity().clone().setY(0);
        if (dir.lengthSquared() > 0) dir.normalize();
        target.setVelocity(dir.multiply(1.1).setY(0.4));

        target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS,
                20 * cfg("chaos_snowball.blind-seconds", 2), 0));
        int freeze = cfg("chaos_snowball.freeze-seconds", 3);
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * freeze, 2));
        if (!hasHat(target)) {
            target.setFreezeTicks(target.getMaxFreezeTicks());
        }
        Location at = target.getLocation().add(0, 1, 0);
        target.getWorld().spawnParticle(Particle.SNOWFLAKE, at, 40, 0.4, 0.6, 0.4, 0.05);
        target.getWorld().playSound(at, Sound.BLOCK_GLASS_BREAK, 1f, 1.6f);
    }

    // ---------- Totem Zimowej Mocy ----------

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!"winter_totem".equals(plugin.items().idOf(e.getItem()))) return;

        e.setCancelled(true);
        Player p = e.getPlayer();
        long left = remaining(p, "totem");
        if (left > 0) {
            actionBar(p, "&cTotem odpoczywa: &f" + left + "s");
            return;
        }
        startCooldown(p, "totem", cfg("winter_totem.cooldown", 60));
        startField(p);
    }

    private void startField(Player owner) {
        final Location center = owner.getLocation().clone();
        final World world = center.getWorld();
        if (world == null) return;
        final double radius = cfg("winter_totem.radius", 5);
        final int duration = cfg("winter_totem.duration", 10);
        final UUID ownerId = owner.getUniqueId();

        world.playSound(center, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1.2f, 0.8f);

        new BukkitRunnable() {
            int second = 0;

            @Override
            public void run() {
                if (second >= duration) {
                    cancel();
                    return;
                }
                for (int i = 0; i < 40; i++) {
                    double angle = i * Math.PI * 2 / 40;
                    world.spawnParticle(Particle.SNOWFLAKE,
                            center.getX() + Math.cos(angle) * radius,
                            center.getY() + 0.2,
                            center.getZ() + Math.sin(angle) * radius,
                            1, 0, 0, 0, 0);
                }
                world.spawnParticle(Particle.END_ROD, center.getX(), center.getY() + 1.2, center.getZ(),
                        8, 0.3, 0.6, 0.3, 0.01);

                for (Player pl : world.getPlayers()) {
                    if (pl.getGameMode() == GameMode.SPECTATOR) continue;
                    if (pl.getLocation().distanceSquared(center) > radius * radius) continue;
                    if (pl.getUniqueId().equals(ownerId)) {
                        pl.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 40, 1));
                        pl.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 40, 0));
                    } else {
                        pl.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1));
                    }
                }
                second++;
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    // ---------- Prezenty + odpornosc na zamrozenie ----------

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        if (killer == null) return;

        if ("mikolaj_sword".equals(plugin.items().idOf(killer.getInventory().getItemInMainHand()))) {
            dropGift(victim.getLocation());
        }
        if (hasHat(victim)) {
            dropGift(victim.getLocation());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFreezeDamage(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FREEZE) return;
        if (e.getEntity() instanceof Player p && hasHat(p)) {
            e.setCancelled(true);
        }
    }
}
