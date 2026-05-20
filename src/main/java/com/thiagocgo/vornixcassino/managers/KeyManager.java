//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by FernFlower decompiler)
//

package com.thiagocgo.vornixcassino.managers;

import com.thiagocgo.vornixcassino.VornixCassino;
import com.thiagocgo.vornixcassino.config.ConfigHandler;
import com.thiagocgo.vornixcassino.config.MessageHandler;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public class KeyManager implements Listener {
    private final VornixCassino plugin;
    private final ConfigHandler configHandler;
    private final MessageHandler messageHandler;
    private final NamespacedKey KEY_IDENTIFIER;

    public KeyManager(VornixCassino plugin, ConfigHandler configHandler, MessageHandler messageHandler) {
        this.plugin = plugin;
        this.configHandler = configHandler;
        this.messageHandler = messageHandler;
        this.KEY_IDENTIFIER = new NamespacedKey(plugin, "cassino_key");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void preventKeyPlace(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        ItemStack item = event.getItem();
        if (item == null) return;

        // VERIFICAÇÃO ADICIONADA: Se o bloco clicado for uma Crate, interrompe este evento
        // e deixa o CrateListener (que cuida de abrir a roleta e consumir a chave) agir.
        org.bukkit.block.Block clickedBlock = event.getClickedBlock();
        if (clickedBlock != null && plugin.getCrateManager().getCrateAt(clickedBlock.getLocation()) != null) {
            return;
        }

        // Material + NBT = chave do sistema
        if (item.getType().name().contains("TRIPWIRE_HOOK")
                && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(KEY_IDENTIFIER, PersistentDataType.STRING)) {

            event.setCancelled(true);
            event.getPlayer().sendMessage("§cChaves não podem ser colocadas no chão.");
        }
    }

    public ItemStack createKey(String crateType, int amount) {
        ConfigHandler.CrateConfig config = plugin.getCrateManager().getCrateConfig(crateType);
        if (config == null) return null;

        Material keyMaterial = Material.matchMaterial(config.getKeyItem());
        if (keyMaterial == null) {
            plugin.getDebugLogger().warning("Material de chave inválido para " + crateType + ": " + config.getKeyItem());
            return null;
        }

        ItemStack key = new ItemStack(keyMaterial, amount);
        ItemMeta meta = key.getItemMeta();
        if (meta == null) return key;

        meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', config.getKeyName()));
        meta.addEnchant(Enchantment.LURE, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        meta.setLore(List.of("§8Chave Oficial do VornixCassino"));
        meta.getPersistentDataContainer().set(KEY_IDENTIFIER, PersistentDataType.STRING, crateType);
        key.setItemMeta(meta);
        return key;
    }

    public void giveKey(Player player, String crateType, int amount) {
        ItemStack key = this.createKey(crateType, amount);
        if (key != null) {
            player.getInventory().addItem(key);
        } else {
            Map<String, String> placeholders = new HashMap();
            placeholders.put("type", crateType);
            player.sendMessage(this.messageHandler.getMessage("invalid-crate-type", placeholders));
        }

    }

    public boolean isValidKey(ItemStack item, String crateType) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }

        ItemMeta meta = item.getItemMeta();

        // Verifica se tem a NBT que marca como chave oficial
        if (!meta.getPersistentDataContainer().has(KEY_IDENTIFIER, PersistentDataType.STRING)) {
            return false;
        }

        String storedType = meta.getPersistentDataContainer().get(KEY_IDENTIFIER, PersistentDataType.STRING);
        if (!crateType.equals(storedType)) {
            return false;
        }

        // === NOVO: pega o material esperado da config da crate ===
        ConfigHandler.CrateConfig config = plugin.getCrateManager().getCrateConfig(crateType);
        if (config == null) {
            return false;
        }

        Material expectedMaterial = Material.matchMaterial(config.getKeyItem());
        if (expectedMaterial == null || item.getType() != expectedMaterial) {
            return false;
        }

        // Verifica nome e lore (opcional, mas mantém segurança)
        String expectedName = ChatColor.translateAlternateColorCodes('&', config.getKeyName());
        if (!meta.getDisplayName().equals(expectedName)) {
            return false;
        }

        String officialLoreLine = ChatColor.translateAlternateColorCodes('&', "§8Chave Oficial do VornixCassino");
        return meta.hasLore() && meta.getLore().contains(officialLoreLine);
    }

    public boolean consumeKey(Player player, String crateType) {
        for(int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (this.isValidKey(item, crateType)) {
                // CORREÇÃO: Evita bugs com amounts zerados
                if (item.getAmount() > 1) {
                    item.setAmount(item.getAmount() - 1);
                } else {
                    player.getInventory().setItem(i, null);
                }
                return true;
            }
        }
        return false;
    }

    public boolean isKeyItem(ItemStack item) {
        if (item != null && item.getType() == Material.TRIPWIRE_HOOK && item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            return meta.getPersistentDataContainer().has(this.KEY_IDENTIFIER, PersistentDataType.STRING);
        } else {
            return false;
        }
    }
}
