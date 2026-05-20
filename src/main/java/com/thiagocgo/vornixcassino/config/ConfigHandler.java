package com.thiagocgo.vornixcassino.config;

import com.thiagocgo.vornixcassino.VornixCassino;
import com.thiagocgo.vornixcassino.utils.CustomItem;
import com.thiagocgo.vornixcassino.utils.DebugLogger;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ConfigHandler {
    private final JavaPlugin plugin;
    private FileConfiguration config;
    private final MessageHandler messageHandler;
    private DebugLogger debugLogger;

    // Deixei apenas as que você vai usar por padrão!
    private static final String[] DEFAULT_CRATE_FILES = new String[]{"pvp.yml", "vip.yml", "daily.yml", "spawner.yml"};

    public ConfigHandler(JavaPlugin plugin) {
        this.plugin = plugin;
        this.loadConfigOnly();
        this.messageHandler = new MessageHandler((VornixCassino)plugin);
    }

    private void loadConfigOnly() {
        File configFile = new File(this.plugin.getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            this.plugin.saveResource("config.yml", false);
        }
        this.config = this.plugin.getConfig();
    }

    public void initializeAfterDebug() {
        this.debugLogger = ((VornixCassino)this.plugin).getDebugLogger();
        this.saveDefaultCrateFiles();
    }

    public void saveDefaultCrateFiles() {
        if (this.debugLogger == null) return;
        File cratesFolder = new File(this.plugin.getDataFolder(), "crates");
        if (!cratesFolder.exists()) {
            cratesFolder.mkdirs();
        }
        for (String crate : DEFAULT_CRATE_FILES) {
            File file = new File(cratesFolder, crate);
            if (file.exists()) continue;
            try {
                this.plugin.saveResource("crates/" + crate, false);
                this.debugLogger.debug("Arquivo padrão criado: crates/" + crate);
            } catch (IllegalArgumentException e) {
                // Silencioso se o dev não colocou no resources
            }
        }
    }

    public Map<String, CrateConfig> loadCrates() {
        HashMap<String, CrateConfig> crates = new HashMap<>();
        File cratesDir = new File(this.plugin.getDataFolder(), "crates");
        if (!cratesDir.exists()) {
            cratesDir.mkdirs();
            return crates;
        }
        File[] files = cratesDir.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null || files.length == 0) return crates;

        for (File file : files) {
            String fileName = file.getName();
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            if (cfg.getKeys(false).isEmpty()) continue;

            String crateName = cfg.getKeys(false).iterator().next();
            ConfigurationSection section = cfg.getConfigurationSection(crateName);
            if (section == null) continue;

            String material = section.getString("material");
            String displayName = section.getString("display-name");
            String keyItem = section.getString("keys.item");
            String keyName = section.getString("keys.display-name");

            // Lendo bordas
            int previewSize = section.getInt("preview-size", 27);
            int slotsUteis = section.getInt("slots-uteis", previewSize);

            if (material == null || displayName == null || keyItem == null || keyName == null) continue;

            Material crateMat = Material.getMaterial(material.toUpperCase());
            if (crateMat == null || !crateMat.name().endsWith("SHULKER_BOX")) continue;

            Material keyMat = Material.getMaterial(keyItem.toUpperCase());
            if (keyMat == null) continue;

            ArrayList<CustomItem> items = new ArrayList<>();
            ConfigurationSection itemsSec = section.getConfigurationSection("items");
            if (itemsSec != null) {
                for (String key : itemsSec.getKeys(false)) {
                    ConfigurationSection itemSec = itemsSec.getConfigurationSection(key);
                    if (itemSec == null || itemSec.getDouble("chance", 0.0) <= 0.0) continue;

                    String type = itemSec.getString("type", "ITEM").toUpperCase();
                    String displayNameItem = itemSec.getString("display-name");
                    int amount = itemSec.getInt("amount", 1);
                    List<String> enchantments = itemSec.getStringList("enchantments");
                    List<String> lore = itemSec.getStringList("lore");
                    boolean glow = itemSec.getBoolean("glow", false);
                    double chance = itemSec.getDouble("chance");

                    if (type.equals("KEY")) {
                        String keyType = itemSec.getString("key-type");
                        if (keyType == null) continue;
                        items.add(new CustomItem("KEY", null, amount, displayNameItem, enchantments, chance, keyType, this, null, key, lore, glow, null, null, null));
                        continue;
                    }

                    if (type.equals("COMMAND")) {
                        List<String> cmds = itemSec.getStringList("commands");
                        if (cmds.isEmpty()) continue;

                        Material visualMat = Material.GOLD_NUGGET;
                        String matStr = itemSec.getString("material");
                        if (matStr != null) {
                            if (matStr.startsWith("minecraft:profile=")) {
                                visualMat = Material.PLAYER_HEAD;
                            } else {
                                Material m = Material.getMaterial(matStr.toUpperCase());
                                if (m != null) visualMat = m;
                            }
                        }
                        items.add(new CustomItem("COMMAND", visualMat, amount, displayNameItem, enchantments, chance, null, this, cmds, key, lore, glow, null, null, matStr != null && matStr.startsWith("minecraft:profile=") ? matStr.substring(18) : null));
                        continue;
                    }

                    if (type.equals("SKULL")) {
                        String skullData = itemSec.getString("skull", "");
                        String ownerName = null;
                        String texture = null;
                        String profileUrl = null;

                        if (skullData.startsWith("minecraft:profile=")) {
                            profileUrl = skullData.substring(18);
                        } else if (skullData.contains(":")) {
                            String[] parts = skullData.split(":", 2);
                            texture = parts[0];
                        } else if (!skullData.isEmpty()) {
                            ownerName = skullData;
                        }

                        items.add(new CustomItem("SKULL", Material.PLAYER_HEAD, amount, displayNameItem, enchantments, chance, null, this, null, key, lore, glow, ownerName, texture, profileUrl));
                        continue;
                    }

                    if (type.equals("SPAWNER")) {
                        String mob = itemSec.getString("mob");
                        if (mob == null || mob.isEmpty()) continue;
                        mob = mob.toUpperCase();
                        String matStr = itemSec.getString("material", mob + "_SPAWN_EGG");
                        Material visualMat = Material.getMaterial(matStr.toUpperCase());
                        if (visualMat == null) visualMat = Material.ZOMBIE_SPAWN_EGG;

                        items.add(new CustomItem("COMMAND", visualMat, amount, displayNameItem, enchantments, chance, null, this, List.of("spawner give {player} " + mob), key, lore, glow, null, null, null));
                        continue;
                    }

                    String matStr = itemSec.getString("material");
                    if (matStr == null) continue;
                    Material itemMat = Material.getMaterial(matStr.toUpperCase());
                    if (itemMat == null) continue;

                    items.add(new CustomItem("ITEM", itemMat, amount, displayNameItem, enchantments, chance, null, this, null, key, lore, glow, null, null, null));
                }
            }
            crates.put(crateName, new CrateConfig(material, displayName, keyItem, keyName, previewSize, slotsUteis, items));
        }
        return crates;
    }

    public FileConfiguration getConfig() { return this.config; }
    public JavaPlugin getPlugin() { return this.plugin; }
    public MessageHandler getMessageHandler() { return this.messageHandler; }
    public int getRouletteCycleDuration() { return this.config.getInt("animation.roulette.cycle-duration", 3) * 20; }
    public int getRouletteInitialTickDelay() { return this.config.getInt("animation.roulette.initial-tick-delay", 2); }
    public double getRouletteSlowdownFactor() { return this.config.getDouble("animation.roulette.slowdown-factor", 1.2); }
    public int getRouletteFinalTickDelay() { return this.config.getInt("animation.roulette.final-tick-delay", 10); }
    public String getRouletteCycleSound() { return this.config.getString("animation.roulette.sound-cycle", "BLOCK_DISPENSER_DISPENSE"); }
    public String getRouletteFinalSound() { return this.config.getString("animation.roulette.sound-final", "ENTITY_PLAYER_LEVELUP"); }
    public String getRouletteCycleParticle() { return this.config.getString("animation.roulette.particle-cycle", "VILLAGER_HAPPY"); }
    public String getRouletteFinalParticle() { return this.config.getString("animation.roulette.particle-final", "FIREWORKS_SPARK"); }
    public String getTeleportCommand() { return this.config.getString("teleport-command", "warp casino"); }

    public void reloadConfig() {
        this.plugin.reloadConfig();
        this.config = this.plugin.getConfig();
        this.messageHandler.reloadMessages();
        this.saveDefaultCrateFiles();
    }

    public boolean isDebugEnabled() { return this.config.getBoolean("debug", false); }

    public static class CrateConfig {
        private final String material;
        private final String displayName;
        private final String keyItem;
        private final String keyName;
        private final int previewSize;
        private final int slotsUteis;
        private final List<CustomItem> items;

        public CrateConfig(String material, String displayName, String keyItem, String keyName, int previewSize, int slotsUteis, List<CustomItem> items) {
            this.material = material;
            this.displayName = displayName;
            this.keyItem = keyItem;
            this.keyName = keyName;
            this.previewSize = previewSize;
            this.slotsUteis = slotsUteis;
            this.items = items;
        }

        public String getMaterial() { return this.material; }
        public String getDisplayName() { return this.displayName; }
        public String getKeyItem() { return this.keyItem; }
        public String getKeyName() { return this.keyName; }
        public int getPreviewSize() { return this.previewSize; }
        public int getSlotsUteis() { return this.slotsUteis; }
        public List<CustomItem> getItems() { return this.items; }
    }
}