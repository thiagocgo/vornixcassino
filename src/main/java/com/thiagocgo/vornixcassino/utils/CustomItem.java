package com.thiagocgo.vornixcassino.utils;

import com.thiagocgo.vornixcassino.VornixCassino;
import com.thiagocgo.vornixcassino.config.ConfigHandler;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;
import org.bukkit.scheduler.BukkitRunnable;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

public class CustomItem {
    private final String type;
    private final Material material;
    private final int amount;
    private final String displayName;
    private final List<String> enchantments;
    private final double chance;
    private final String keyType;
    private final ConfigHandler configHandler;
    private final List<String> commands;
    private final String itemKey;
    private final List<String> lore;
    private final boolean glow;

    private final String skullTexture;
    private final String skullOwnerName;
    private final String skullProfileUrl;
    private final DebugLogger debug;

    public CustomItem(String type, Material material, int amount, String displayName,
                      List<String> enchantments, double chance, String keyType, ConfigHandler configHandler,
                      List<String> commands, String itemKey, List<String> lore, boolean glow,
                      String skullOwnerName, String skullTexture, String skullProfileUrl) {
        this.type = type != null ? type.toUpperCase() : "ITEM";
        this.material = material;
        this.amount = amount;
        this.displayName = displayName;
        this.enchantments = enchantments != null ? enchantments : new ArrayList<>();
        this.chance = chance;
        this.keyType = keyType;
        this.configHandler = configHandler;
        this.commands = commands != null ? commands : new ArrayList<>();
        this.itemKey = itemKey;
        this.lore = lore != null ? lore : new ArrayList<>();
        this.glow = glow;
        this.skullOwnerName = skullOwnerName;
        this.skullTexture = skullTexture;
        this.skullProfileUrl = skullProfileUrl;
        this.debug = ((VornixCassino) configHandler.getPlugin()).getDebugLogger();
    }

    public CustomItem(Material material, String customMaterial, int amount, String displayName,
                      List<String> enchantments, double chance, String keyType, ConfigHandler configHandler,
                      List<String> commands, String itemKey, List<String> lore, boolean glow) {
        this("ITEM", material, amount, displayName, enchantments, chance, keyType, configHandler,
                commands, itemKey, lore, glow, null, null, null);
    }

    // ITEM FINAL QUE VAI PARA O JOGADOR (Totalmente Vanilla para "ITEM")
    public ItemStack toItemStack(ConfigHandler configHandler, String crateDisplayName) {
        ItemStack item = createBaseItemStack();
        if (item == null) return null;

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        // Se for um item comum, envia ele totalmente limpo (vanilla), exceto se tiver enchant
        if ("ITEM".equals(this.type)) {
            if (applyEnchantsAndGlow(meta)) {
                item.setItemMeta(meta);
            }
            return item;
        }

        // Para chaves, comandos, spawners, etc... aplica a customização completa
        boolean modified = false;

        if (this.displayName != null && !this.displayName.isEmpty()) {
            meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', this.displayName));
            modified = true;
        }

        if (this.lore != null && !this.lore.isEmpty()) {
            List<String> coloredLore = new ArrayList<>();
            for (String l : this.lore) {
                coloredLore.add(ChatColor.translateAlternateColorCodes('&', l));
            }
            meta.setLore(coloredLore);
            modified = true;
        }

        if (applyEnchantsAndGlow(meta)) {
            modified = true;
        }

        if (modified) {
            item.setItemMeta(meta);
        } else if ("SKULL".equals(this.type) || this.material == Material.PLAYER_HEAD) {
            item.setItemMeta(meta);
        }

        return item;
    }

    // ITEM QUE APARECE NO GUI E ROLETA (Sempre colorido e bonitinho)
    public ItemStack toPreviewItemStack(ConfigHandler configHandler) {
        ItemStack item = createBaseItemStack();
        if (item == null) return null;

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        // Usa o nome configurado ou o nome dinâmico (caso não tenha display-name)
        meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', getDisplayName()));

        List<String> finalLore = new ArrayList<>();
        String chanceStr = String.format("%.3f", this.chance).replace(",", ".");
        chanceStr = chanceStr.replaceAll("0+$", "").replaceAll("\\.$", "");
        if (chanceStr.isEmpty()) chanceStr = "0";

        if (this.chance < 0.1) {
            finalLore.add("§c§lRARO! §f" + chanceStr + "% de chance");
        } else if (this.chance < 1.0) {
            finalLore.add("§e§lRaro §f" + chanceStr + "% de chance");
        } else {
            finalLore.add("§f" + chanceStr + "% de chance");
        }

        if (this.lore != null && !this.lore.isEmpty()) {
            finalLore.add("");
            for (String l : this.lore) {
                finalLore.add(ChatColor.translateAlternateColorCodes('&', l));
            }
        }

        meta.setLore(finalLore);
        applyEnchantsAndGlow(meta);

        // Glow extra se for raro
        if (this.chance < 1.0) {
            meta.addEnchant(Enchantment.LURE, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createBaseItemStack() {
        if ("SKULL".equals(this.type) || this.material == Material.PLAYER_HEAD) {
            ItemStack head = new ItemStack(Material.PLAYER_HEAD, this.amount);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            if (meta == null) return head;

            if (this.skullProfileUrl != null && !this.skullProfileUrl.isEmpty()) {
                try {
                    URL url = new URL(this.skullProfileUrl);
                    PlayerProfile pp = Bukkit.createPlayerProfile(UUID.randomUUID());
                    PlayerTextures textures = pp.getTextures();
                    textures.setSkin(url);
                    pp.setTextures(textures);
                    meta.setOwnerProfile(pp);
                    head.setItemMeta(meta);
                    return head;
                } catch (MalformedURLException ignored) {}
            }

            if (this.skullTexture != null && !this.skullTexture.isEmpty()) {
                try {
                    String json = new String(Base64.getDecoder().decode(this.skullTexture));
                    String urlPart = json.split("\"url\":\"")[1].split("\"")[0];
                    URL url = new URL(urlPart);

                    PlayerProfile pp = Bukkit.createPlayerProfile(UUID.randomUUID());
                    PlayerTextures textures = pp.getTextures();
                    textures.setSkin(url);
                    pp.setTextures(textures);
                    meta.setOwnerProfile(pp);
                    head.setItemMeta(meta);
                    return head;
                } catch (Exception ignored) {}
            }

            if (this.skullOwnerName != null && !this.skullOwnerName.isEmpty()) {
                meta.setOwner(this.skullOwnerName);
            }

            head.setItemMeta(meta);
            return head;
        }

        if (this.material == null) return null;
        return new ItemStack(this.material, this.amount);
    }

    private boolean applyEnchantsAndGlow(ItemMeta meta) {
        boolean changed = false;
        if (this.enchantments != null && !this.enchantments.isEmpty()) {
            for (String ench : this.enchantments) {
                String[] p = ench.split(":");
                Enchantment e = Enchantment.getByKey(NamespacedKey.minecraft(p[0].toLowerCase()));
                if (e != null) {
                    int level = p.length > 1 ? Integer.parseInt(p[1]) : 1;
                    meta.addEnchant(e, level, true);
                    changed = true;
                }
            }
        }
        if (this.glow) {
            meta.addEnchant(Enchantment.LURE, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            changed = true;
        }
        return changed;
    }

    public void executeCommands(final Player player) {
        if (this.commands == null || this.commands.isEmpty()) return;

        final String playerName = player.getName();
        final Server server = this.configHandler.getPlugin().getServer();

        new BukkitRunnable() {
            @Override
            public void run() {
                for (String cmd : commands) {
                    String formatted = cmd.replace("{player}", playerName);
                    try {
                        server.dispatchCommand(server.getConsoleSender(), formatted);
                    } catch (Exception e) {
                        debug.warning("Erro ao executar comando da crate: " + formatted);
                    }
                }
                player.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(""));
            }
        }.runTask(this.configHandler.getPlugin());
    }

    public double getChance() { return chance; }
    public List<String> getCommands() { return commands; }
    public String getType() { return type; }

    public String getDisplayName() {
        // Se tem nome configurado, usa ele
        if (displayName != null && !displayName.isEmpty()) {
            return displayName;
        }

        // Se NÃO tem nome configurado e é um item Vanilla, formata o nome dele bonitinho
        if (material != null) {
            String friendlyName = material.name().replace("_", " ").toLowerCase();
            String[] words = friendlyName.split(" ");
            StringBuilder sb = new StringBuilder();
            for (String w : words) {
                if (w.length() > 0) {
                    sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(" ");
                }
            }
            return "&f" + amount + "x " + sb.toString().trim();
        }

        return "&6Recompensa";
    }

    public String getItemKey() { return itemKey; }
    public List<String> getLore() { return lore; }
    public boolean isGlow() { return glow; }
}