package com.thiagocgo.vornixcassino.managers;

import com.thiagocgo.vornixcassino.VornixCassino;
import com.thiagocgo.vornixcassino.config.ConfigHandler;
import com.thiagocgo.vornixcassino.utils.CustomItem;
import com.thiagocgo.vornixcassino.utils.DebugLogger;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class LogManager {
    private final ConfigHandler configHandler;
    private final Logger logger;
    private final File logsDir;
    private final SimpleDateFormat dateFormat;
    private final DebugLogger debug;

    public LogManager(ConfigHandler configHandler) {
        this.configHandler = configHandler;
        this.logger = configHandler.getPlugin().getLogger();
        this.logsDir = new File(configHandler.getPlugin().getDataFolder(), "logs");
        this.dateFormat = new SimpleDateFormat("yyyy-MM-dd");
        this.debug = ((VornixCassino)configHandler.getPlugin()).getDebugLogger();
        this.initializeLogsDirectory();
        this.cleanOldLogs();
    }

    private void initializeLogsDirectory() {
        if (!this.logsDir.exists()) {
            if (this.logsDir.mkdirs()) {
                this.logger.info("Logs directory created at " + this.logsDir.getAbsolutePath());
            } else {
                this.logger.severe("Failed to create logs directory at " + this.logsDir.getAbsolutePath());
            }
        }
    }

    private void cleanOldLogs() {
        File[] logFiles = this.logsDir.listFiles((dir, name) -> name.endsWith(".yml"));
        if (logFiles == null) {
            return;
        }
        long sevenDaysAgo = System.currentTimeMillis() - 604800000L;
        for (File file : logFiles) {
            try {
                String dateStr = file.getName().replace(".yml", "");
                Date fileDate = this.dateFormat.parse(dateStr);
                if (fileDate.getTime() >= sevenDaysAgo) continue;
                if (file.delete()) {
                    this.logger.info("Deleted old log file: " + file.getName());
                    continue;
                }
                this.logger.warning("Failed to delete old log file: " + file.getName());
            }
            catch (Exception e) {
                this.logger.warning("Error processing log file " + file.getName() + ": " + e.getMessage());
            }
        }
    }

    public void logCrateActivity(Player player, String crateType, CustomItem rewardItem, ItemStack reward, ItemStack extraItem, double odds) {
        String dateStr = this.dateFormat.format(new Date());
        File logFile = new File(this.logsDir, dateStr + ".yml");
        YamlConfiguration logConfig = YamlConfiguration.loadConfiguration(logFile);
        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        String path = "logs." + System.currentTimeMillis();
        logConfig.set(path + ".player", player.getName());
        logConfig.set(path + ".uuid", player.getUniqueId().toString());
        logConfig.set(path + ".crate_type", crateType);
        logConfig.set(path + ".timestamp", timestamp);
        logConfig.set(path + ".reward_item", reward != null ? (reward.getItemMeta().hasDisplayName() ? reward.getItemMeta().getDisplayName() : reward.getType().name()) : "Command Reward");
        logConfig.set(path + ".reward_odds", String.format("%.2f", odds));
        logConfig.set(path + ".reward_type", reward != null ? reward.getType().name() : "NONE");
        logConfig.set(path + ".reward_amount", reward != null ? reward.getAmount() : 0);
        if (rewardItem != null && rewardItem.getCommands() != null && !rewardItem.getCommands().isEmpty()) {
            logConfig.set(path + ".commands_executed", rewardItem.getCommands());
        }
        if (extraItem != null) {
            logConfig.set(path + ".extra_item", extraItem.getItemMeta().hasDisplayName() ? extraItem.getItemMeta().getDisplayName() : extraItem.getType().name());
            logConfig.set(path + ".extra_item_type", extraItem.getType().name());
            logConfig.set(path + ".extra_item_amount", extraItem.getAmount());
        }
        logConfig.set(path + ".world", player.getWorld().getName());
        logConfig.set(path + ".location", String.format("%.2f, %.2f, %.2f", player.getLocation().getX(), player.getLocation().getY(), player.getLocation().getZ()));
        try {
            logConfig.save(logFile);
            this.debug.debug("Logged crate activity for player " + player.getName() + " in " + logFile.getName());
        }
        catch (IOException e) {
            this.debug.severe("Failed to save log file " + logFile.getName() + ": " + e.getMessage());
        }
    }
}

