package com.thiagocgo.vornixcassino.managers;

import com.thiagocgo.vornixcassino.VornixCassino;
import com.thiagocgo.vornixcassino.config.ConfigHandler;
import com.thiagocgo.vornixcassino.utils.CrateObject;
import com.thiagocgo.vornixcassino.utils.DebugLogger;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.ShulkerBox;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

public class CrateManager {
    private static CrateManager instance;
    private final ConfigHandler configHandler;
    private final Map<String, ConfigHandler.CrateConfig> crateConfigs;
    private final Map<UUID, CrateObject> placedCrates;
    private final File cratesFile;
    private FileConfiguration cratesConfig;
    private final Map<UUID, BukkitRunnable> playerTasks = new HashMap<>();
    private final DebugLogger debug;

    public CrateManager(ConfigHandler configHandler) {
        this.configHandler = configHandler;
        this.crateConfigs = configHandler.loadCrates();
        this.placedCrates = new HashMap<>();
        VornixCassino plugin = (VornixCassino)configHandler.getPlugin();
        this.debug = plugin.getDebugLogger();
        if (this.debug == null) {
            plugin.getLogger().severe("DebugLogger é null no CrateManager! Inicialização falhou.");
            throw new IllegalStateException("DebugLogger não inicializado");
        }
        this.cratesFile = new File(plugin.getDataFolder(), "crates.yml");
        this.cratesConfig = YamlConfiguration.loadConfiguration(this.cratesFile);
        this.createCratesFileIfNotExists();
        this.loadCratesFromFile();
        this.startParticleTask();
        instance = this;
    }

    public static CrateManager getInstance() { return instance; }

    private void createCratesFileIfNotExists() {
        if (!this.cratesFile.exists()) {
            try {
                if (this.cratesFile.getParentFile() != null) {
                    this.cratesFile.getParentFile().mkdirs();
                }
                if (this.cratesFile.createNewFile()) {
                    this.debug.essential("crates.yml criado com sucesso.");
                }
            } catch (IOException e) {
                this.debug.severe("Falha ao criar crates.yml: " + e.getMessage());
            }
        }
        this.cratesConfig = YamlConfiguration.loadConfiguration(this.cratesFile);
    }

    public boolean placeCrate(Player player, String crateType, Location location) {
        if (!this.crateConfigs.containsKey(crateType)) {
            HashMap<String, String> placeholders = new HashMap<>();
            placeholders.put("type", crateType);
            player.sendMessage(this.configHandler.getMessageHandler().getMessage("invalid-crate-type", placeholders));
            return false;
        }
        ConfigHandler.CrateConfig config = this.crateConfigs.get(crateType);
        Location blockLocation = new Location(location.getWorld(), Math.floor(location.getX()) + 0.5, Math.floor(location.getY()), Math.floor(location.getZ()) + 0.5);
        Block block = blockLocation.getBlock();
        block.setType(Material.valueOf(config.getMaterial()));
        BlockState blockState = block.getState();
        if (blockState instanceof ShulkerBox shulkerBox) {
            shulkerBox.setCustomName(ChatColor.translateAlternateColorCodes('&', config.getDisplayName()));
            shulkerBox.update();
        }
        CrateObject crate = new CrateObject(UUID.randomUUID(), crateType, blockLocation);
        this.placedCrates.put(crate.getId(), crate);
        this.saveCrateToFile(crate);
        HashMap<String, String> placeholders = new HashMap<>();
        placeholders.put("type", crateType);
        player.sendMessage(this.configHandler.getMessageHandler().getMessage("crate-placed", placeholders));
        return true;
    }

    public CrateObject getCrateAt(Location location) {
        return this.placedCrates.values().stream().filter(crate -> crate.getLocation().getBlockX() == location.getBlockX() && crate.getLocation().getBlockY() == location.getBlockY() && crate.getLocation().getBlockZ() == location.getBlockZ() && crate.getLocation().getWorld().equals(location.getWorld())).findFirst().orElse(null);
    }

    public ConfigHandler.CrateConfig getCrateConfig(String crateType) { return this.crateConfigs.get(crateType); }
    public Map<UUID, CrateObject> getPlacedCrates() { return this.placedCrates; }

    public void loadCratesFromFile() {
        if (!this.cratesFile.exists()) return;

        ConfigurationSection cratesSection = this.cratesConfig.getConfigurationSection("crates");
        if (cratesSection == null) return;

        for (String uuid : cratesSection.getKeys(false)) {
            String path = "crates." + uuid;
            String type = this.cratesConfig.getString(path + ".type");
            String worldName = this.cratesConfig.getString(path + ".world");
            double x = this.cratesConfig.getDouble(path + ".x");
            double y = this.cratesConfig.getDouble(path + ".y");
            double z = this.cratesConfig.getDouble(path + ".z");

            World world = this.configHandler.getPlugin().getServer().getWorld(worldName);
            if (world == null) {
                this.debug.severe("Mundo '" + worldName + "' não encontrado para crate " + uuid + ". Ignorando.");
                continue;
            }

            Location location = new Location(world, Math.floor(x) + 0.5, Math.floor(y), Math.floor(z) + 0.5);
            ConfigHandler.CrateConfig config = this.crateConfigs.get(type);

            // SISTEMA ANTI CAIXA-FANTASMA
            if (config == null) {
                this.debug.warning("Crate '" + type + "' não existe mais nos arquivos! Removendo bloco de " + uuid);
                Block block = location.getBlock();
                if (block.getType().name().endsWith("SHULKER_BOX")) {
                    block.setType(Material.AIR);
                }
                this.cratesConfig.set(path, null);
                try { this.cratesConfig.save(this.cratesFile); } catch (IOException ignored) {}
                continue;
            }

            Block block = location.getBlock();
            if (!block.getType().name().endsWith("SHULKER_BOX")) {
                block.setType(Material.valueOf(config.getMaterial()));
            }

            BlockState blockState = block.getState();
            if (!(blockState instanceof ShulkerBox shulkerBox)) continue;

            shulkerBox.setCustomName(ChatColor.translateAlternateColorCodes('&', config.getDisplayName()));
            shulkerBox.update(true);
            CrateObject crate = new CrateObject(UUID.fromString(uuid), type, location);
            this.placedCrates.put(crate.getId(), crate);
        }
    }

    private void saveCrateToFile(CrateObject crate) {
        String path = "crates." + crate.getId().toString();
        this.cratesConfig.set(path + ".type", crate.getCrateType());
        this.cratesConfig.set(path + ".world", crate.getLocation().getWorld().getName());
        this.cratesConfig.set(path + ".x", crate.getLocation().getX());
        this.cratesConfig.set(path + ".y", crate.getLocation().getY());
        this.cratesConfig.set(path + ".z", crate.getLocation().getZ());
        try {
            this.cratesConfig.save(this.cratesFile);
        } catch (IOException e) {
            this.debug.warning("Erro ao salvar crate " + crate.getId() + ": " + e.getMessage());
        }
    }

    public void removeCrate(UUID crateId) {
        CrateObject crate = this.placedCrates.get(crateId);
        if (crate != null) {
            Block block = crate.getLocation().getBlock();
            if (block.getType().name().endsWith("SHULKER_BOX")) {
                block.setType(Material.AIR);
            }
            this.placedCrates.remove(crateId);
            this.cratesConfig.set("crates." + crateId.toString(), null);
            try {
                this.cratesConfig.save(this.cratesFile);
            } catch (IOException e) {
                this.debug.warning("Erro ao salvar crates.yml ao remover crate.");
            }
        }
    }

    public void reloadCrates() {
        this.crateConfigs.clear();
        this.crateConfigs.putAll(this.configHandler.loadCrates());
        this.loadCratesFromFile();
    }

    private void startParticleTask() {
        new BukkitRunnable(){
            public void run() {
                for (CrateObject crate : new ArrayList<>(CrateManager.this.placedCrates.values())) {
                    Location loc = crate.getLocation();
                    Block block = loc.getBlock();
                    if (block.getType().name().endsWith("SHULKER_BOX")) {
                        Location particleLoc = loc.clone().add(0.5, 0.5, 0.5);
                        loc.getWorld().spawnParticle(Particle.ENCHANTMENT_TABLE, particleLoc, 10, 0.5, 0.5, 0.5, 0.1);
                        loc.getWorld().spawnParticle(Particle.SPELL_WITCH, particleLoc, 5, 0.5, 0.5, 0.5, 0.1);
                        continue;
                    }
                    CrateManager.this.removeCrate(crate.getId());
                }
            }
        }.runTaskTimer(this.configHandler.getPlugin(), 0L, 10L);
    }

    public void saveAllCrates() {
        for (CrateObject crate : this.placedCrates.values()) {
            this.saveCrateToFile(crate);
        }
    }

    public void animateShulker(final Block block, boolean open, final Runnable onComplete, final Player player) {
        if (block.getState() instanceof ShulkerBox) {
            final Location loc = block.getLocation().add(0.5, 1.0, 0.5);
            block.getWorld().playSound(loc, open ? Sound.BLOCK_SHULKER_BOX_OPEN : Sound.BLOCK_SHULKER_BOX_CLOSE, 1.0f, 1.0f);
            block.getWorld().spawnParticle(Particle.SMOKE_NORMAL, loc, 10, 0.3, 0.3, 0.3, 0.05);
            if (open) {
                final CrateManager crateManager = this;
                BukkitRunnable task = new BukkitRunnable() {
                    int ticks = 0;
                    final int duration = 60;
                    @Override
                    public void run() {
                        if (this.ticks >= this.duration || player != null && !player.isOnline()) {
                            block.getWorld().playSound(loc, Sound.BLOCK_SHULKER_BOX_CLOSE, 1.0f, 1.0f);
                            if (onComplete != null) onComplete.run();
                            if (player != null) crateManager.removePlayerTask(player.getUniqueId());
                            this.cancel();
                            return;
                        }
                        block.getWorld().spawnParticle(Particle.END_ROD, loc, 5, 0.3, 0.3, 0.3, 0.05);
                        this.ticks += 10;
                    }
                };
                task.runTaskTimer(crateManager.configHandler.getPlugin(), 0L, 10L);
                if (player != null) {
                    this.playerTasks.put(player.getUniqueId(), task);
                }
            } else if (onComplete != null) {
                onComplete.run();
            }
        }
    }

    public BukkitRunnable getPlayerTask(UUID playerId) { return this.playerTasks.get(playerId); }
    public void removePlayerTask(UUID playerId) { this.playerTasks.remove(playerId); }
    public Set<String> getCrateConfigKeys() { return this.crateConfigs.keySet(); }
}