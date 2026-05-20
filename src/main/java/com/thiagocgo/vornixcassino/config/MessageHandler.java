package com.thiagocgo.vornixcassino.config;

import com.thiagocgo.vornixcassino.VornixCassino;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;
import org.bukkit.ChatColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

public class MessageHandler {
    private final VornixCassino plugin;
    private FileConfiguration messagesConfig;
    private final File messagesFile;
    private String prefix;
    private final Logger logger;

    public MessageHandler(VornixCassino plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.messagesFile = new File(plugin.getDataFolder(), "messages.yml");
        this.loadMessages();
    }

    private void loadMessages() {
        if (!this.messagesFile.exists()) {
            this.logger.info("messages.yml not found, saving default from resources");
            this.plugin.saveResource("messages.yml", false);
        } else {
            this.logger.info("Found existing messages.yml at " + this.messagesFile.getAbsolutePath());
        }

        try {
            this.messagesConfig = YamlConfiguration.loadConfiguration(this.messagesFile);
            this.prefix = ChatColor.translateAlternateColorCodes('&', this.messagesConfig.getString("prefix", "[VornixMC] "));
            this.logger.info("Loaded messages.yml successfully. Prefix: " + this.prefix);
            ConfigurationSection messagesSection = this.messagesConfig.getConfigurationSection("messages");
            if (messagesSection != null) {
                this.logger.info("Available message keys: " + messagesSection.getKeys(false));
            } else {
                this.logger.warning("No 'messages' section found in messages.yml");
            }
        } catch (Exception e) {
            this.logger.severe("Failed to load messages.yml: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public void reloadMessages() {
        try {
            this.messagesConfig = YamlConfiguration.loadConfiguration(this.messagesFile);
            this.prefix = ChatColor.translateAlternateColorCodes('&', this.messagesConfig.getString("prefix", "[VornixMC] "));
            this.logger.info("Reloaded messages.yml successfully from " + this.messagesFile.getAbsolutePath() + ". Prefix: " + this.prefix);
            ConfigurationSection messagesSection = this.messagesConfig.getConfigurationSection("messages");
            if (messagesSection != null) {
                this.logger.info("Available message keys after reload: " + messagesSection.getKeys(false));
            } else {
                this.logger.warning("No 'messages' section found in messages.yml after reload");
            }
        } catch (Exception e) {
            this.logger.severe("Failed to reload messages.yml: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public String getMessage(String key, Map<String, String> placeholders) {
        String message = this.messagesConfig.getString("messages." + key);
        if (message == null) {
            this.logger.warning("Message key not found: " + key);
            message = "Mensagem não encontrada: " + key;
        }

        // AQUI ESTÁ A MÁGICA: Substitui os placeholders ANTES de traduzir as cores!
        if (placeholders != null) {
            for(Map.Entry<String, String> entry : placeholders.entrySet()) {
                String value = entry.getValue() != null ? entry.getValue() : "";
                message = message.replace("{" + entry.getKey() + "}", value);
            }
        }

        // O prefixo já foi traduzido no load. Traduzimos o resto e juntamos.
        return this.prefix + ChatColor.translateAlternateColorCodes('&', message);
    }

    public String getMessage(String key) {
        return this.getMessage(key, new HashMap<>());
    }

    public String getPrefix() {
        return this.prefix;
    }
}