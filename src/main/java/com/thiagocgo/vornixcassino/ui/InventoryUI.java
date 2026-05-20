package com.thiagocgo.vornixcassino.ui;

import com.thiagocgo.vornixcassino.config.ConfigHandler;
import com.thiagocgo.vornixcassino.utils.CrateObject;
import com.thiagocgo.vornixcassino.utils.CustomItem;
import com.thiagocgo.vornixcassino.managers.CrateManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

public class InventoryUI implements Listener {
    private final CrateManager crateManager;

    public InventoryUI(CrateManager crateManager) {
        this.crateManager = crateManager;
    }

    public void openCratePreview(Player player, String crateType, ConfigHandler configHandler) {
        ConfigHandler.CrateConfig config = crateManager.getCrateConfig(crateType);
        if (config == null) return;

        String title = "§6§lVORNIX§5§lMC §8- " + ChatColor.translateAlternateColorCodes('&', config.getDisplayName());

        // Ajusta o tamanho da GUI (sempre múltiplos de 9)
        int size = config.getPreviewSize();
        if (size % 9 != 0 || size > 54) size = 27;

        CassinoInventoryHolder holder = new CassinoInventoryHolder("preview", 0, crateType);
        Inventory inv = Bukkit.createInventory(holder, size, title);

        int maxSlots = config.getSlotsUteis();
        int slot = 0;

        for (CustomItem customItem : config.getItems()) {
            if (slot >= maxSlots || slot >= size) break;
            ItemStack item = customItem.toPreviewItemStack(configHandler);
            if (item != null) inv.setItem(slot++, item);
        }

        // Aplica a borda de vidro cinza se sobrar espaço
        if (maxSlots < size) {
            ItemStack borderItem = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
            ItemMeta borderMeta = borderItem.getItemMeta();
            if (borderMeta != null) {
                borderMeta.setDisplayName("§7x");
                borderMeta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                borderItem.setItemMeta(borderMeta);
            }
            for (int i = maxSlots; i < size; i++) {
                inv.setItem(i, borderItem);
            }
        }

        player.openInventory(inv);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof CassinoInventoryHolder holder) {
            if ("preview".equals(holder.getGuiType())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInventoryClose(InventoryCloseEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (!(holder instanceof CassinoInventoryHolder cassinoHolder)) return;

        if (!"preview".equals(cassinoHolder.getGuiType())) return;

        Player player = (Player) event.getPlayer();

        BukkitRunnable task = this.crateManager.getPlayerTask(player.getUniqueId());
        if (task != null) {
            task.cancel();
            this.crateManager.removePlayerTask(player.getUniqueId());
        }

        CrateObject crate = this.crateManager.getCrateAt(
                player.getLocation().getBlock().getRelative(0, -1, 0).getLocation()
        );
        if (crate != null) {
            Location soundLoc = crate.getLocation().add(0.5, 1.0, 0.5);
            soundLoc.getWorld().playSound(soundLoc, Sound.BLOCK_SHULKER_BOX_CLOSE, 1.0F, 1.0F);
        }
    }
}