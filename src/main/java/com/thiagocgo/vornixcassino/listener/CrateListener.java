package com.thiagocgo.vornixcassino.listener;

import com.thiagocgo.vornixcassino.VornixCassino;
import com.thiagocgo.vornixcassino.animation.CrateRouletteAnimation;
import com.thiagocgo.vornixcassino.config.ConfigHandler;
import com.thiagocgo.vornixcassino.config.MessageHandler;
import com.thiagocgo.vornixcassino.utils.CrateObject;
import com.thiagocgo.vornixcassino.utils.CustomItem;
import com.thiagocgo.vornixcassino.managers.CrateManager;
import com.thiagocgo.vornixcassino.managers.DailyCrateManager;
import com.thiagocgo.vornixcassino.managers.KeyManager;
import com.thiagocgo.vornixcassino.managers.LogManager;
import com.thiagocgo.vornixcassino.ui.InventoryUI;
import com.thiagocgo.vornixcassino.utils.DebugLogger;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Random;

public class CrateListener implements Listener {
    private final CrateManager crateManager;
    private final KeyManager keyManager;
    private final ConfigHandler configHandler;
    private final MessageHandler messageHandler;
    private final InventoryUI inventoryUI;
    private final CrateRouletteAnimation crateAnimation;
    private final Random random = new Random();
    private final DailyCrateManager dailyCrateManager;
    private final DebugLogger debug;

    public CrateListener(CrateManager crateManager, KeyManager keyManager, ConfigHandler configHandler,
                         MessageHandler messageHandler, LogManager logManager, DailyCrateManager dailyCrateManager) {
        this.crateManager = crateManager;
        this.keyManager = keyManager;
        this.configHandler = configHandler;
        this.messageHandler = messageHandler;
        this.inventoryUI = new InventoryUI(crateManager);
        this.crateAnimation = ((VornixCassino) configHandler.getPlugin()).getCrateAnimation();
        this.dailyCrateManager = dailyCrateManager;
        this.debug = ((VornixCassino) configHandler.getPlugin()).getDebugLogger();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onCrateInteract(PlayerInteractEvent event) {
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        if (event.getClickedBlock() == null || !event.getClickedBlock().getType().name().endsWith("SHULKER_BOX")) return;

        Player player = event.getPlayer();
        Block block = event.getClickedBlock();
        CrateObject crate = crateManager.getCrateAt(block.getLocation());
        if (crate == null) return;

        event.setCancelled(true);

        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            if (!player.isOp()) player.sendMessage(messageHandler.getMessage("crate-break-denied"));
            return;
        }

        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        String crateType = crate.getCrateType();

        // DAILY CRATE
        if (crateType.equalsIgnoreCase("daily")) {
            boolean sneaking = player.isSneaking();
            ItemStack hand = player.getInventory().getItemInMainHand();

            if (hand.getType() == Material.AIR && !sneaking) {
                crateManager.animateShulker(block, true, () -> {}, player);
                inventoryUI.openCratePreview(player, crateType, configHandler);
                player.sendMessage("§6§l Para abrir a crate daily clique com §eshift + botão direito§6§l!");
                return;
            }

            if (sneaking && hand.getType() == Material.AIR) {
                if (!dailyCrateManager.canOpenDailyCrate(player)) {
                    long remaining = dailyCrateManager.getRemainingTime(player);
                    String time = dailyCrateManager.formatRemainingTime(remaining);
                    HashMap<String, String> ph = new HashMap<>();
                    ph.put("time", time);
                    player.sendMessage(dailyCrateManager.getMessageHandler().getMessage("daily-crate-cooldown", ph));
                    return;
                }

                crateManager.animateShulker(block, true, () -> {}, player);
                CustomItem rewardedItem = drawItem(crateType);
                crateAnimation.startRouletteAnimation(player, crateType, block, rewardedItem);
                return;
            }
            player.sendMessage("§6§l Para abrir a crate daily clique com §eshift + botão direito§6§l!");
            return;
        }

        // NORMAL CRATE
        if (player.getInventory().getItemInMainHand().getType() == Material.AIR) {
            crateManager.animateShulker(block, true, () -> {}, player);
            inventoryUI.openCratePreview(player, crateType, configHandler);
            return;
        }

        if (crateAnimation.isPlayerInAnimation(player.getUniqueId())) {
            player.sendMessage(messageHandler.getMessage("wait-animation"));
            return;
        }

        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!keyManager.isValidKey(hand, crateType)) {
            player.sendMessage(messageHandler.getMessage("wrong-key"));
            return;
        }

        if (keyManager.consumeKey(player, crateType)) {
            CustomItem rewardedItem = drawItem(crateType);
            crateAnimation.startRouletteAnimation(player, crateType, block, rewardedItem);
        } else {
            player.sendMessage(messageHandler.getMessage("no-valid-key"));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (block.getType().name().endsWith("SHULKER_BOX")) {
            CrateObject crate = crateManager.getCrateAt(block.getLocation());
            if (crate != null) {
                event.setCancelled(true);
                event.getPlayer().sendMessage("§cPara remover uma crate, use o comando: /cassino crate remove <id>");
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> crateManager.getCrateAt(block.getLocation()) != null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> crateManager.getCrateAt(block.getLocation()) != null);
    }

    // AGORA RETORNA SÓ O CUSTOMITEM (Muito mais direto)
    private CustomItem drawItem(String crateType) {
        var config = crateManager.getCrateConfig(crateType);
        if (config == null || config.getItems().isEmpty()) return null;

        double roll = random.nextDouble() * 100.0;
        double sum = 0.0;

        for (CustomItem item : config.getItems()) {
            sum += item.getChance();
            if (roll <= sum) {
                return item;
            }
        }
        return config.getItems().get(0); // Fallback
    }
}