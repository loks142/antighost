package me.antighost;

import org.bukkit.Material;
import org.bukkit.entity.Player;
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

    // No totem in hand: use one from the inventory
    @EventHandler(priority = EventPriority.HIGH)
    public void onNoTotem(EntityResurrectEvent e) {
        if (!(e.getEntity() instanceof Player p) || !e.isCancelled() || e.getHand() != null) return;
        int slot = p.getInventory().first(Material.TOTEM_OF_UNDYING);
        if (slot < 0) return;
        org.bukkit.inventory.ItemStack totem = p.getInventory().getItem(slot);
        totem.setAmount(totem.getAmount() - 1);
        e.setCancelled(false);
        syncInventory(p);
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
