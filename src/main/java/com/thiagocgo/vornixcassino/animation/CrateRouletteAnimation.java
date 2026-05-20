package com.thiagocgo.vornixcassino.animation;

import com.thiagocgo.vornixcassino.config.ConfigHandler;
import com.thiagocgo.vornixcassino.config.MessageHandler;
import com.thiagocgo.vornixcassino.utils.CustomItem;
import com.thiagocgo.vornixcassino.managers.CrateManager;
import com.thiagocgo.vornixcassino.managers.KeyManager;
import com.thiagocgo.vornixcassino.managers.LogManager;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.logging.Logger;

public class CrateRouletteAnimation implements Listener {

    private final CrateManager crateManager;
    private final KeyManager keyManager;
    private final ConfigHandler configHandler;
    private final MessageHandler messageHandler;
    private final LogManager logManager;
    private final Logger logger;
    private final Random random = new Random();

    private final Map<UUID, String> playersInAnimation = new HashMap<>();
    private final Map<UUID, BukkitRunnable> animationTasks = new HashMap<>();
    private final Map<UUID, Boolean> allowClose = new HashMap<>();

    public CrateRouletteAnimation(CrateManager crateManager, KeyManager keyManager, ConfigHandler configHandler,
                                  MessageHandler messageHandler, LogManager logManager) {
        this.crateManager = crateManager;
        this.keyManager = keyManager;
        this.configHandler = configHandler;
        this.messageHandler = messageHandler;
        this.logManager = logManager;
        this.logger = configHandler.getPlugin().getLogger();
    }

    public boolean isPlayerInAnimation(UUID playerId) {
        return playersInAnimation.containsKey(playerId);
    }

    public void removePlayerFromAnimation(UUID playerId) {
        playersInAnimation.remove(playerId);
        BukkitRunnable task = animationTasks.remove(playerId);
        if (task != null) task.cancel();
    }

    public void clearAllAnimations() {
        for (UUID id : new ArrayList<>(animationTasks.keySet())) {
            BukkitRunnable task = animationTasks.get(id);
            if (task != null) task.cancel();
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) {
                p.closeInventory();
            }
        }
        animationTasks.clear();
        playersInAnimation.clear();
        allowClose.clear();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player player) {
            if (playersInAnimation.containsKey(player.getUniqueId())) {
                e.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;

        UUID id = p.getUniqueId();
        if (!playersInAnimation.containsKey(id)) return;

        if (Boolean.TRUE.equals(allowClose.getOrDefault(id, false))) {
            removePlayerFromAnimation(id);
            allowClose.remove(id);
            return;
        }

        p.sendMessage(messageHandler.getMessage("cannot-close-animation"));

        new BukkitRunnable() {
            @Override
            public void run() {
                if (p.isOnline() && playersInAnimation.containsKey(id)) {
                    p.openInventory(e.getInventory());
                }
            }
        }.runTaskLater(configHandler.getPlugin(), 1L);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();

        if (!playersInAnimation.containsKey(id)) return;

        String crateType = playersInAnimation.get(id);
        removePlayerFromAnimation(id);
        allowClose.remove(id);

        if (crateType.equalsIgnoreCase("daily")) {
            logger.info("Player " + p.getName() + " saiu do servidor durante animação da Daily Crate.");
        } else {
            logger.info("Player " + p.getName() + " saiu do servidor durante animação da crate " + crateType + ". Chave devolvida.");
            keyManager.giveKey(p, crateType, 1);
        }
    }

    private Particle getParticle(String name) {
        try { return Particle.valueOf(name); }
        catch (Exception ex) { return Particle.VILLAGER_HAPPY; }
    }

    private Sound getSound(String name) {
        try { return Sound.valueOf(name); }
        catch (Exception ex) { return Sound.BLOCK_NOTE_BLOCK_PLING; }
    }

    public void startRouletteAnimation(Player player, String crateType, Block block, CustomItem rewardedCustomItem) {
        ConfigHandler.CrateConfig config = crateManager.getCrateConfig(crateType);
        if (config == null || rewardedCustomItem == null) {
            player.sendMessage(messageHandler.getMessage("invalid-crate"));
            return;
        }

        playersInAnimation.put(player.getUniqueId(), crateType);
        String title = "§6§lVORNIX§5§lMC §8- " + ChatColor.translateAlternateColorCodes('&', config.getDisplayName()) + " - Roleta";
        Inventory inv = Bukkit.createInventory(null, 27, title);

        ItemStack glassPane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta gm = glassPane.getItemMeta();
        gm.setDisplayName("§7x");
        glassPane.setItemMeta(gm);

        int[] borderSlots = {0,1,2,3,4,5,6,7,8,9,10,16,17,18,19,20,21,22,23,24,25,26};
        for (int s : borderSlots) inv.setItem(s, glassPane.clone());

        List<ItemStack> cycleItems = new ArrayList<>();
        List<Double> weights = new ArrayList<>();

        for (CustomItem ci : config.getItems()) {
            ItemStack visual = ci.toPreviewItemStack(configHandler);
            if (visual == null || visual.getType() == Material.AIR) {
                visual = new ItemStack(Material.GOLD_NUGGET);
                ItemMeta meta = visual.getItemMeta();
                meta.setDisplayName("§cItem Bugado");
                visual.setItemMeta(meta);
            }
            cycleItems.add(visual.clone());
            weights.add(ci.getChance());
        }

        player.openInventory(inv);

        boolean isRare = rewardedCustomItem.getChance() < 1.0;

        List<Material> glassColors = Arrays.asList(
                Material.RED_STAINED_GLASS_PANE, Material.BLUE_STAINED_GLASS_PANE,
                Material.GREEN_STAINED_GLASS_PANE, Material.YELLOW_STAINED_GLASS_PANE,
                Material.PURPLE_STAINED_GLASS_PANE, Material.CYAN_STAINED_GLASS_PANE,
                Material.MAGENTA_STAINED_GLASS_PANE
        );

        new RouletteTask(
                player, title, crateType, inv, block,
                getSound(configHandler.getRouletteFinalSound()),
                getParticle(configHandler.getRouletteFinalParticle()),
                rewardedCustomItem, isRare, glassPane, glassColors, borderSlots,
                cycleItems, weights
        ).runTaskTimer(configHandler.getPlugin(), 0L, 1L);
    }

    private class RouletteTask extends BukkitRunnable {
        private final Player player;
        private final String title;
        private final String crateType;
        private final Inventory inv;
        private final Block block;
        private final Sound finalSound;
        private final Particle finalParticle;
        private final CustomItem finalRewardedItem;
        private final boolean isRare;
        private final ItemStack glassPane;
        private final List<Material> glassColors;
        private final int[] borderSlots;
        private final List<ItemStack> cycleItems;
        private final List<Double> weights;

        private int ticks = 0;
        private int glassIndex = 0;
        private final int totalTicks = configHandler.getRouletteCycleDuration();
        private final int stopTick = totalTicks - 5;
        private final int[] slots = {11, 12, 13, 14, 15};
        private final ItemStack[] currentItems = new ItemStack[5];

        public RouletteTask(Player player, String title, String crateType, Inventory inv,
                            Block block, Sound finalSound, Particle finalParticle,
                            CustomItem finalRewardedItem, boolean isRare, ItemStack glassPane,
                            List<Material> glassColors, int[] borderSlots, List<ItemStack> cycleItems, List<Double> weights) {
            this.player = player;
            this.title = title;
            this.crateType = crateType;
            this.inv = inv;
            this.block = block;
            this.finalSound = finalSound;
            this.finalParticle = finalParticle;
            this.finalRewardedItem = finalRewardedItem;
            this.isRare = isRare;
            this.glassPane = glassPane;
            this.glassColors = glassColors;
            this.borderSlots = borderSlots;
            this.cycleItems = cycleItems;
            this.weights = weights;

            animationTasks.put(player.getUniqueId(), this);
        }

        @Override
        public void run() {
            if (!player.isOnline() || player.getOpenInventory().getTopInventory() != inv) {
                removePlayerFromAnimation(player.getUniqueId());

                if (crateType.equalsIgnoreCase("daily")) {
                    if (player.isOnline()) player.sendMessage(messageHandler.getMessage("animation-cancelled-daily"));
                } else {
                    keyManager.giveKey(player, crateType, 1);
                    if (player.isOnline()) player.sendMessage(messageHandler.getMessage("animation-cancelled"));
                }
                cancel();
                return;
            }

            if (ticks >= totalTicks) {
                ConfigHandler.CrateConfig cc = crateManager.getCrateConfig(crateType);
                String crateDisplayName = cc != null ? cc.getDisplayName() : "§6Crate Desconhecida";

                ItemStack centerDisplay = finalRewardedItem.toPreviewItemStack(configHandler);
                if (centerDisplay != null) {
                    inv.setItem(13, centerDisplay);
                }

                block.getWorld().playSound(block.getLocation(), finalSound, 1.0f, 1.0f);
                block.getWorld().spawnParticle(finalParticle, block.getLocation().add(0.5, 1.0, 0.5), 50, 0.5, 0.5, 0.5, 0.1);

                ItemStack physicalReward = finalRewardedItem.toItemStack(configHandler, crateDisplayName);

                logManager.logCrateActivity(player, crateType, finalRewardedItem, physicalReward, null, finalRewardedItem.getChance());

                if (finalRewardedItem.getCommands() != null && !finalRewardedItem.getCommands().isEmpty()) {
                    finalRewardedItem.executeCommands(player);
                } else if (physicalReward != null) {
                    // LÓGICA DE DROP INTELIGENTE (Não perde o item!)
                    HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(physicalReward);
                    if (!leftover.isEmpty()) {
                        player.sendMessage(messageHandler.getMessage("inventory-full"));
                        for (ItemStack drop : leftover.values()) {
                            player.getWorld().dropItemNaturally(player.getLocation(), drop);
                        }
                    }
                }

                if (crateType.equalsIgnoreCase("daily")) {
                    com.thiagocgo.vornixcassino.VornixCassino plugin = (com.thiagocgo.vornixcassino.VornixCassino) configHandler.getPlugin();
                    plugin.getDailyCrateManager().setLastUsed(player);
                }

                Map<String, String> ph = new HashMap<>();
                ph.put("item", finalRewardedItem.getDisplayName());
                ph.put("crate", crateType);
                player.sendMessage(messageHandler.getMessage("reward-received", ph));

                if (isRare) {
                    Map<String, String> bc = new HashMap<>();
                    bc.put("player", player.getName());
                    bc.put("type", crateType);
                    bc.put("crate_display", ChatColor.translateAlternateColorCodes('&', crateDisplayName));
                    bc.put("item", ph.get("item"));
                    Bukkit.broadcastMessage(messageHandler.getMessage("rare-item-broadcast", bc));
                }

                allowClose.put(player.getUniqueId(), true);

                new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (player.isOnline()) player.closeInventory();
                        removePlayerFromAnimation(player.getUniqueId());
                        allowClose.remove(player.getUniqueId());
                    }
                }.runTaskLater(configHandler.getPlugin(), 20L);

                cancel();
                return;
            }

            double currentTime = ticks / 20.0;
            glassPane.setType(glassColors.get(glassIndex));
            for (int s : borderSlots) inv.setItem(s, glassPane.clone());

            if (ticks >= stopTick) {
                if (ticks == stopTick) {
                    currentItems[4] = finalRewardedItem.toPreviewItemStack(configHandler);
                    for (int i = 0; i < 4; i++) currentItems[i] = weightedRandomItem();
                } else {
                    System.arraycopy(currentItems, 1, currentItems, 0, 4);
                    currentItems[4] = weightedRandomItem();
                }
            } else {
                for (int i = 0; i < 5; i++) {
                    currentItems[i] = i < 4 ? currentItems[i + 1] : weightedRandomItem();
                }
            }

            for (int i = 0; i < 5; i++) {
                inv.setItem(slots[i], currentItems[i]);
            }

            float pitch = (float) (2.0 - (2.0 - 0.5) * Math.min(currentTime, 2.7) / 2.7);
            block.getWorld().playSound(block.getLocation(), getSound(configHandler.getRouletteCycleSound()), 0.5f, pitch);
            block.getWorld().spawnParticle(getParticle(configHandler.getRouletteCycleParticle()), block.getLocation().add(0.5, 1.0, 0.5), 10, 0.3, 0.3, 0.3, 0.05);

            glassIndex = (glassIndex + 1) % glassColors.size();
            ticks++;
        }

        private ItemStack weightedRandomItem() {
            double total = weights.stream().mapToDouble(Double::doubleValue).sum();
            double roll = random.nextDouble() * total;
            double cum = 0.0;
            for (int i = 0; i < cycleItems.size(); i++) {
                cum += weights.get(i);
                if (roll <= cum) return cycleItems.get(i).clone();
            }
            return cycleItems.get(0).clone();
        }
    }
}