package me.antighost;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.damage.DamageSource;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class AntiGhost extends JavaPlugin implements Listener {

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
    }

    private final java.util.Set<java.util.UUID> waiting = new java.util.HashSet<>();
    private final java.util.Set<java.util.UUID> finishing = new java.util.HashSet<>();

    // Late totem swap: hold a lethal hit for a moment (based on ping)
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLethal(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || finishing.contains(p.getUniqueId())) return;
        if (waiting.contains(p.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID
                || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        if (e.getFinalDamage() < p.getHealth()) return;
        if (isTotem(p.getInventory().getItemInMainHand()) || isTotem(p.getInventory().getItemInOffHand())) return;
        if (!p.getInventory().contains(Material.TOTEM_OF_UNDYING)) return;

        e.setCancelled(true);
        waiting.add(p.getUniqueId());
        DamageSource source = e.getDamageSource();
        long ticks = Math.max(3, Math.min(7, p.getPing() / 50 + 3));
        getServer().getScheduler().runTaskLater(this, () -> {
            waiting.remove(p.getUniqueId());
            if (!p.isOnline() || p.isDead()) return;
            finishing.add(p.getUniqueId());
            p.setNoDamageTicks(0);
            p.damage(1000, source); // a totem in hand saves them here
            finishing.remove(p.getUniqueId());
        }, ticks);
    }

    // Quitting while a hit is held must not dodge the death
    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (waiting.remove(p.getUniqueId())) p.setHealth(0);
    }

    // Ghost totem: resend the inventory after a totem pops
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPop(EntityResurrectEvent e) {
        if (e.getEntity() instanceof Player p) syncInventory(p);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (isTotem(e.getMainHandItem()) || isTotem(e.getOffHandItem())) syncInventory(e.getPlayer());
    }

    // Ghost players (hits not landing): re-show the player
    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        refresh(e.getPlayer());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent e) {
        refresh(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        if (e.getFrom().getWorld() == e.getTo().getWorld()
                && e.getFrom().distanceSquared(e.getTo()) > 64 * 64) refresh(e.getPlayer());
    }

    private boolean isTotem(org.bukkit.inventory.ItemStack item) {
        return item != null && item.getType() == Material.TOTEM_OF_UNDYING;
    }

    private void syncInventory(Player p) {
        getServer().getScheduler().runTask(this, () -> {
            if (p.isOnline()) p.updateInventory();
        });
        getServer().getScheduler().runTaskLater(this, () -> {
            if (p.isOnline()) p.updateInventory();
        }, 5L);
    }

    private void refresh(Player p) {
        getServer().getScheduler().runTaskLater(this, () -> {
            if (!p.isOnline()) return;
            for (Player other : getServer().getOnlinePlayers()) {
                // canSee keeps vanished players hidden
                if (other.equals(p) || !other.canSee(p)) continue;
                other.hidePlayer(this, p);
                other.showPlayer(this, p);
            }
        }, 5L);
    }
}
