package com.thiagocgo.vornixcassino.managers;

import com.thiagocgo.vornixcassino.VornixCassino;
import com.thiagocgo.vornixcassino.config.ConfigHandler;
import com.thiagocgo.vornixcassino.config.MessageHandler;
import com.thiagocgo.vornixcassino.utils.DebugLogger;
import java.io.File;
import java.io.IOException;
import java.util.UUID;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public class DailyCrateManager {
    private final ConfigHandler configHandler;
    private final MessageHandler messageHandler;
    private final File dataFile;
    private final FileConfiguration dataConfig;
    private final DebugLogger debug;

    public DailyCrateManager(ConfigHandler configHandler) {
        this.configHandler = configHandler;
        this.messageHandler = configHandler.getMessageHandler();
        this.dataFile = new File(configHandler.getPlugin().getDataFolder(), "daily_crate_data.yml");
        this.dataConfig = YamlConfiguration.loadConfiguration(this.dataFile);
        this.debug = ((VornixCassino)configHandler.getPlugin()).getDebugLogger();
        this.loadData();
    }

    private void loadData() {
        if (!this.dataFile.exists()) {
            try {
                this.dataFile.createNewFile();
            }
            catch (IOException e) {
                this.debug.severe("Erro ao criar daily_crate_data.yml: " + e.getMessage());
            }
        }
    }

    public void saveData() {
        try {
            this.dataConfig.save(this.dataFile);
        }
        catch (IOException e) {
            this.debug.warning("Erro ao salvar daily_crate_data.yml: " + e.getMessage());
        }
    }

    public boolean canOpenDailyCrate(Player player) {
        UUID uuid = player.getUniqueId();
        long lastUsed = this.dataConfig.getLong("players." + uuid + ".last-used", 0L);
        long cooldown = 86400000L;
        return System.currentTimeMillis() - lastUsed >= cooldown;
    }

    public void setLastUsed(Player player) {
        UUID uuid = player.getUniqueId();
        this.dataConfig.set("players." + uuid + ".last-used", System.currentTimeMillis());
        this.saveData();
    }

    public long getRemainingTime(Player player) {
        UUID uuid = player.getUniqueId();
        long lastUsed = this.dataConfig.getLong("players." + uuid + ".last-used", 0L);
        long cooldown = 86400000L;
        long remaining = cooldown - (System.currentTimeMillis() - lastUsed);
        return Math.max(0L, remaining);
    }

    public String formatRemainingTime(long millis) {
        long seconds = millis / 1000L;
        long hours = seconds / 3600L;
        long minutes = seconds % 3600L / 60L;
        return String.format("%02dh %02dm", hours, minutes);
    }

    public MessageHandler getMessageHandler() {
        return this.messageHandler;
    }
}

