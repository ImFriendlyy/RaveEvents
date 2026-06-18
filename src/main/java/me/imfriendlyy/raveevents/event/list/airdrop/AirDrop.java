package me.imfriendlyy.raveevents.event.list.airdrop;

import lombok.Getter;
import me.imfriendlyy.raveevents.RaveEventsPlugin;
import me.imfriendlyy.raveevents.event.EventType;
import me.imfriendlyy.raveevents.event.RaveEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class AirDrop extends RaveEvent {

    private final RaveEventsPlugin plugin;
    private BukkitTask particleTask;
    private BukkitTask hologramTask;
    @Getter private AirDropState state = AirDropState.CLOSED;
    private int openingSecondsLeft;
    private int curTick = 0;
    private final List<TextDisplay> hologramLines = new ArrayList<>();
    private static final NamespacedKey AIRDROP_KEY = new NamespacedKey("raveevents", "airdrop");

    public AirDrop(RaveEventsPlugin plugin) {
        super(
                "airdrop",
                plugin.getConfigManager().getString("events.common.airdrop.event-name", "Аирдроп"),
                EventType.COMMON,
                plugin.getConfigManager().getInt("events.common.airdrop.general-time", 600)
        );
        this.plugin = plugin;
    }

    public void onFirstOpen(Player activator) {
        if (state != AirDropState.CLOSED) return;
        openingSecondsLeft = plugin.getConfigManager().getInt("events.common.airdrop.open-time", 90);
        state = AirDropState.OPENING;
        
        String template = plugin.getMessagesManager().getMessage("airdrop.events.airdrop.opening-broadcast");
        if (template != null && !template.isBlank()) {
            plugin.getTextFormatter().broadcast(template, Map.of(
                    "player", activator.getName()
            ));
        }
    }

    public void onFullOpened() {
        if (state != AirDropState.OPENING) return;
        state = AirDropState.OPENED;
        fillAirdropLoot();
        
        Location loc = getLocation();
        if (loc != null && loc.getWorld() != null) {
            String template = plugin.getMessagesManager().getMessage("airdrop.events.airdrop.opened-broadcast");
            if (template != null && !template.isBlank()) {
                plugin.getTextFormatter().broadcast(template, Map.of(
                        "x", String.valueOf(loc.getBlockX()),
                        "y", String.valueOf(loc.getBlockY()),
                        "z", String.valueOf(loc.getBlockZ())
                ));
            }
            
            loc.getWorld().playSound(loc, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.5f, 0.8f);
            loc.getWorld().playSound(loc, Sound.BLOCK_ENDER_CHEST_OPEN, 2.0f, 0.8f);
        }
    }

    public boolean isAirDropBlock(Block block) {
        if (block.getType() != Material.BARREL) return false;
        if (!(block.getState() instanceof org.bukkit.block.Barrel barrel)) return false;
        return barrel.getPersistentDataContainer().has(AIRDROP_KEY, PersistentDataType.BOOLEAN);
    }

    @Override
    public void onStart() {
        Location location = getLocation();
        if (location == null) {
            plugin.getLogger().warning("Cancel airdrop spawn. Location == null");
            return;
        }
        state = AirDropState.CLOSED;
        spawnAirDrop(location);
        plugin.getRegionManager().createEventRegion(location, 20, "raveevents_airdrop");
        spawnHologram(location.getBlock());
        startParticleTask(location);
        startHologramTask();
        broadcast(location);
    }

    @Override
    public void onEnd() {
        cancelTask(particleTask);
        cancelTask(hologramTask);
        particleTask = null;
        hologramTask = null;
        removeHologram();
        Location location = getLocation();
        if (location != null && location.getWorld() != null) {
            removeAirDrop(location);
            plugin.getRegionManager().removeEventRegion(location.getWorld(), "raveevents_airdrop");
            plugin.getLogger().info("Airdrop region removed complete.");
        } else {
            plugin.getLogger().warning("Failed to remove airdrop region");
        }
    }

    private void removeAirDrop(Location location) {
        Block block = location.getBlock();
        if (isAirDropBlock(block)) {
            block.setType(Material.AIR, false);
        }
    }

    private void fillAirdropLoot() {
        Location loc = getLocation();
        if (loc == null) return;
        Block block = loc.getBlock();
        if (!(block.getState() instanceof org.bukkit.block.Barrel barrel)) return;

        int maxItems = plugin.getConfigManager().getInt("events.common.airdrop.max-items", 5);
        ConfigurationSection section = plugin.getDataManager().getData().getConfigurationSection("airdrop.drops");

        List<ItemStack> rolledLoot = new ArrayList<>();

        if (section != null) {
            for (String key : section.getKeys(false)) {
                if (rolledLoot.size() >= maxItems) break;

                String path = "airdrop.drops." + key;
                double chance = plugin.getDataManager().getData().getDouble(path + ".chance", 0);
                ItemStack item = plugin.getDataManager().getData().getItemStack(path + ".item");

                if (item != null && ThreadLocalRandom.current().nextDouble(100.0) < chance) {
                    rolledLoot.add(item.clone());
                }
            }
        }

        Inventory inv = barrel.getInventory();
        inv.clear();

        for (ItemStack item : rolledLoot) {
            int slot;
            do {
                slot = ThreadLocalRandom.current().nextInt(inv.getSize());
            } while (inv.getItem(slot) != null);
            inv.setItem(slot, item);
        }
    }

    private void broadcast(Location location) {
        String msg = plugin.getMessagesManager().getMessage("airdrop.events.airdrop.start-broadcast");
        
        if (msg == null || msg.isBlank()) {
            plugin.getLogger().warning("Broadcasting aborted: Message not found in messages.yml");
            return;
        }
        
        plugin.getTextFormatter().broadcast(msg, Map.of(
                "x", String.valueOf(location.getBlockX()),
                "y", String.valueOf(location.getBlockY()),
                "z", String.valueOf(location.getBlockZ()),
                "name", getName(),
                "type", getType().getDisplayName()
        ));
    }

    private void spawnHologram(Block block) {
        double height = plugin.getConfigManager().getDouble("events.common.airdrop.hologram.height", 1.5);
        List<String> lines = getLinesForCurrentState();
        for (int i = 0; i < lines.size(); i++) {
            double y = block.getY() + height + (lines.size() - 1 - i) * 0.3;
            Location loc = new Location(block.getWorld(), block.getX() + 0.5, y, block.getZ() + 0.5);
            TextDisplay display = (TextDisplay) block.getWorld().spawnEntity(loc, EntityType.TEXT_DISPLAY);
            display.text(MiniMessage.miniMessage().deserialize(lines.get(i)));
            display.setBillboard(Display.Billboard.CENTER);
            display.setSeeThrough(false);
            display.setPersistent(false);
            display.setShadowed(true);
            display.setAlignment(TextDisplay.TextAlignment.CENTER);
            hologramLines.add(display);
        }
    }

    private void updateHologram() {
        List<String> lines = getLinesForCurrentState();
        if (lines.size() != hologramLines.size()) {
            Location location = getLocation();
            if (location == null) return;
            removeHologram();
            spawnHologram(location.getBlock());
            return;
        }
        for (int i = 0; i < hologramLines.size(); i++)
            hologramLines.get(i).text(MiniMessage.miniMessage().deserialize(lines.get(i)));
    }

    private void removeHologram() {
        hologramLines.forEach(Entity::remove);
        hologramLines.clear();
    }

    private List<String> getLinesForCurrentState() {
        String prefix = "events.common.airdrop.hologram.";
        return switch (state) {
            case CLOSED  -> plugin.getConfigManager().getStringList(prefix + "lines-closed");
            case OPENING -> plugin.getConfigManager().getStringList(prefix + "lines-opening")
                    .stream().map(l -> l.replace("{time}", String.valueOf(openingSecondsLeft))).toList();
            case OPENED  -> plugin.getConfigManager().getStringList(prefix + "lines-opened");
        };
    }

    private void startParticleTask(Location location) {
        particleTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!isActive()) { cancelTask(particleTask); return; }
            spawnRedstoneParticles(location, curTick++);
        }, 0L, 1L);
    }

    private void startHologramTask() {
        hologramTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!isActive()) {
                cancelTask(hologramTask);
                return;
            }
            if (state == AirDropState.OPENING && --openingSecondsLeft <= 0) onFullOpened();
            updateHologram();
        }, 20L, 20L);
    }

    private void cancelTask(BukkitTask task) {
        if (task != null) task.cancel();
    }

    private void spawnAirDrop(Location location) {
        Block block = location.getBlock();
        block.setType(Material.BARREL);
        if (block.getState() instanceof org.bukkit.block.Barrel barrel) {
            barrel.getPersistentDataContainer().set(AIRDROP_KEY, PersistentDataType.BOOLEAN, true);
            barrel.update();
        }
    }

    private void spawnRedstoneParticles(Location blockLocation, int tick) {
        World world = blockLocation.getWorld();
        if (world == null) return;
        Location center = blockLocation.clone().add(0.5, 3.5, 0.5);
        Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(220, 15, 15), 2.5f);
        
        double maxHeight = 6.0;
        for (double y = 0; y < maxHeight; y += 0.2) {
            double radius = 0.5 + (y * 0.15);
            double angle = (y * 2.0) - (tick * 0.2);
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            
            world.spawnParticle(
                    Particle.DUST,
                    center.clone().add(x, y, z),
                    3, 
                    0.2, 0.2, 0.2, 
                    dust
            );
        }
    }
}
