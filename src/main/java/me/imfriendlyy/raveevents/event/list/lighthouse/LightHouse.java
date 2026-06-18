package me.imfriendlyy.raveevents.event.list.lighthouse;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardReader;
import com.sk89q.worldedit.function.operation.Operations;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.session.ClipboardHolder;
import com.sk89q.worldedit.world.block.BlockTypes;
import me.imfriendlyy.raveevents.RaveEventsPlugin;
import me.imfriendlyy.raveevents.event.EventType;
import me.imfriendlyy.raveevents.event.RaveEvent;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class LightHouse extends RaveEvent {

    private final RaveEventsPlugin plugin;

    private BukkitTask particleTask;
    private BukkitTask rewardTask;
    private BukkitTask activationTask;

    private boolean activated = false;

    // позиция маяка в схематике
    private Location beaconLocation;

    // ненулевые блоки схематики — для удаления по окончании
    private final List<Location> placedBlocks = new ArrayList<>();

    public LightHouse(RaveEventsPlugin plugin) {
        super(
                "lighthouse",
                plugin.getConfigManager().getString("events.rare.lighthouse.event-name", "Загадочный маяк"),
                EventType.RARE,
                plugin.getConfigManager().getInt("events.rare.lighthouse.general-time", 420)
        );
        this.plugin = plugin;
    }

    @Override
    public void onStart() {
        Location location = getLocation();
        if (location == null || location.getWorld() == null) {
            plugin.getLogger().warning("Маяк: location == null, отмена спавна");
            return;
        }

        Location flat = findFlatLocation(location.getWorld());
        if (flat == null) {
            plugin.getLogger().warning("Маяк: не удалось найти ровную площадку за 100 попыток");
            return;
        }
        setLocation(flat);

        List<Location> beacons = pasteSchematic(flat);
        if (beacons == null) {
            plugin.getEventManager().stopEvent(this);
            return;
        }
        beaconLocation = beacons.isEmpty() ? flat : beacons.get(0);
        if (beacons.size() > 1) {
            plugin.getLogger().info("Маяк: найдено " + beacons.size() + " маяков");
        }

        plugin.getRegionManager().createLighthouseRegion(
                flat,
                plugin.getConfigManager().getInt("events.rare.lighthouse.region-radius", 20),
                "raveevents_lighthouse"
        );

        startParticleTask(beaconLocation.clone());

        int activationDelay = plugin.getConfigManager().getInt("events.rare.lighthouse.activation-delay", 120);
        activationTask = Bukkit.getScheduler().runTaskLater(plugin, this::activate, (long) activationDelay * 20L);

        broadcast(flat);
    }

    @Override
    public void onEnd() {
        cancelTask(particleTask);
        cancelTask(rewardTask);
        cancelTask(activationTask);

        removeSchematic();

        Location location = getLocation();
        if (location != null && location.getWorld() != null) {
            plugin.getRegionManager().removeEventRegion(location.getWorld(), "raveevents_lighthouse");
        }
        broadcastEnd();
    }

    private void broadcastEnd() {
        String msg = plugin.getMessagesManager().getMessage("lighthouse.events.lighthouse.end-broadcast");
        if (msg == null || msg.isBlank()) return;
        Location loc = beaconLocation != null ? beaconLocation : getLocation();
        int x = loc != null ? loc.getBlockX() : 0;
        int y = loc != null ? loc.getBlockY() : 0;
        int z = loc != null ? loc.getBlockZ() : 0;
        plugin.getTextFormatter().broadcast(msg, Map.of(
                "x", String.valueOf(x),
                "y", String.valueOf(y),
                "z", String.valueOf(z),
                "name", getName(),
                "type", getType().getDisplayName()
        ));
    }

    // вставляет схематику, трекает блоки для удаления, возвращает список найденных маяк позиций
    // возвращает null при критической ошибке
    private List<Location> pasteSchematic(Location pasteAt) {
        String fileName = plugin.getConfigManager().getString("events.rare.lighthouse.schematic-file", "lighthouse.schem");
        File schematicFile = new File(plugin.getDataFolder(), fileName);

        if (!schematicFile.exists()) {
            plugin.getLogger().severe("Маяк: файл схематики не найден — " + schematicFile.getPath());
            return null;
        }

        ClipboardFormat format = ClipboardFormats.findByFile(schematicFile);
        if (format == null) {
            plugin.getLogger().severe("Маяк: неизвестный формат схематики — " + schematicFile.getName());
            return null;
        }

        Clipboard clipboard;
        try (ClipboardReader reader = format.getReader(new FileInputStream(schematicFile))) {
            clipboard = reader.read();
        } catch (IOException e) {
            plugin.getLogger().severe("Маяк: ошибка чтения схематики — " + e.getMessage());
            return null;
        }

        World world = pasteAt.getWorld();
        BlockVector3 pasteOrigin = BlockVector3.at(pasteAt.getBlockX(), pasteAt.getBlockY(), pasteAt.getBlockZ());

        try (EditSession editSession = WorldEdit.getInstance().newEditSessionBuilder()
                .world(BukkitAdapter.adapt(world))
                .build()) {
            Operations.complete(
                    new ClipboardHolder(clipboard)
                            .createPaste(editSession)
                            .to(pasteOrigin)
                            .ignoreAirBlocks(true)
                            .build()
            );
        } catch (Exception e) {
            plugin.getLogger().severe("Маяк: ошибка вставки схематики — " + e.getMessage());
            return null;
        }

        // смещение clipboard origin -> мировые координаты
        BlockVector3 clipOrigin = clipboard.getOrigin();
        int offX = pasteOrigin.x() - clipOrigin.x();
        int offY = pasteOrigin.y() - clipOrigin.y();
        int offZ = pasteOrigin.z() - clipOrigin.z();

        List<Location> beacons = new ArrayList<>();

        for (BlockVector3 pos : clipboard.getRegion()) {
            var blockState = clipboard.getBlock(pos);
            if (blockState.getBlockType().getMaterial().isAir()) continue;

            Location worldLoc = new Location(world, pos.x() + offX, pos.y() + offY, pos.z() + offZ);
            placedBlocks.add(worldLoc);

            if (blockState.getBlockType() == BlockTypes.BEACON) {
                beacons.add(worldLoc);
            }
        }

        plugin.getLogger().info("Маяк: вставлено " + placedBlocks.size() + " блоков, beacon'ов: " + beacons.size());
        return beacons;
    }

    private void removeSchematic() {
        for (Location loc : placedBlocks) {
            loc.getBlock().setType(Material.AIR, false);
        }
        placedBlocks.clear();
    }

    private void activate() {
        if (!isActive()) return;
        activated = true;

        Location loc = beaconLocation;
        if (loc != null && loc.getWorld() != null) {
            loc.getWorld().playSound(loc, Sound.BLOCK_BEACON_ACTIVATE, 2.0f, 1.0f);
            loc.getWorld().playSound(loc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.5f, 0.8f);
        }

        if (loc != null) {
            String msg = plugin.getMessagesManager().getMessage("lighthouse.events.lighthouse.activated-broadcast");
            if (msg != null && !msg.isBlank()) {
                plugin.getTextFormatter().broadcast(msg, Map.of(
                        "x", String.valueOf(loc.getBlockX()),
                        "y", String.valueOf(loc.getBlockY()),
                        "z", String.valueOf(loc.getBlockZ())
                ));
            }
        }

        int rewardInterval = plugin.getConfigManager().getInt("events.rare.lighthouse.reward-interval", 30);
        rewardTask = Bukkit.getScheduler().runTaskTimer(
                plugin, this::giveRewards,
                (long) rewardInterval * 20L,
                (long) rewardInterval * 20L
        );
    }

    private void giveRewards() {
        if (!isActive() || !activated) return;
        Location center = beaconLocation != null ? beaconLocation : getLocation();
        if (center == null || center.getWorld() == null) return;

        int radius     = plugin.getConfigManager().getInt("events.rare.lighthouse.reward-radius", 10);
        double amount  = plugin.getConfigManager().getDouble("events.rare.lighthouse.reward-amount", 500.0);
        int maxPlayers = plugin.getConfigManager().getInt("events.rare.lighthouse.max-rewarded-players", 3);

        Economy economy = plugin.getEconomy();
        if (economy == null) {
            plugin.getLogger().warning("Vault Economy не найден, выдача денег невозможна");
            return;
        }

        int rewarded = 0;
        for (Player player : center.getWorld().getPlayers()) {
            if (rewarded >= maxPlayers) break;
            if (player.getLocation().distance(center) <= radius) {
                economy.depositPlayer(player, amount);
                // звук выдачи денег игроку
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
                String msg = plugin.getMessagesManager().getMessage("lighthouse.reward-received");
                if (msg != null && !msg.isBlank()) {
                    player.sendMessage(plugin.getTextFormatter().format(
                            msg.replace("{amount}", String.valueOf((int) amount))
                    ));
                }
                rewarded++;
            }
        }
    }

    public Location findFlatLocation(World world) {
        int flatRadius = plugin.getConfigManager().getInt("events.rare.lighthouse.schematic-flat-radius", 3);
        int xFrom = plugin.getConfigManager().getInt("events.rare.lighthouse.coordinates.X.From", -2500);
        int xTo   = plugin.getConfigManager().getInt("events.rare.lighthouse.coordinates.X.To",    2500);
        int zFrom = plugin.getConfigManager().getInt("events.rare.lighthouse.coordinates.Z.From", -2500);
        int zTo   = plugin.getConfigManager().getInt("events.rare.lighthouse.coordinates.Z.To",    2500);
        for (int attempt = 0; attempt < 100; attempt++) {
            int cx = ThreadLocalRandom.current().nextInt(xFrom, xTo);
            int cz = ThreadLocalRandom.current().nextInt(zFrom, zTo);
            int cy = world.getHighestBlockYAt(cx, cz);
            Block surface = world.getBlockAt(cx, cy, cz);
            // не спавним на воде и жидкостях
            if (surface.isLiquid()) continue;
            if (isFlatArea(world, cx, cy, cz, flatRadius)) {
                return new Location(world, cx, cy + 1, cz);
            }
        }
        return null;
    }

    private static boolean isFlatArea(World world, int cx, int baseY, int cz, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int y = world.getHighestBlockYAt(cx + dx, cz + dz);
                Block b = world.getBlockAt(cx + dx, y, cz + dz);
                // допуск 1 блок по высоте, никакой воды
                if (Math.abs(y - baseY) > 1 || b.isLiquid()) return false;
            }
        }
        return true;
    }

    private void startParticleTask(Location center) {
        final int[] tick = {0};
        particleTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!isActive()) { cancelTask(particleTask); return; }
            spawnParticles(center, tick[0]++);
        }, 0L, 1L);
    }

    private void spawnParticles(Location base, int tick) {
        World world = base.getWorld();
        if (world == null) return;
        Location center = base.clone().add(0.5, 2.0, 0.5);
        Particle.DustOptions dust = activated
                ? new Particle.DustOptions(Color.fromRGB(0, 200, 255), 2.0f)
                : new Particle.DustOptions(Color.fromRGB(100, 100, 180), 1.5f);

        for (double y = 0; y < 8.0; y += 0.3) {
            double r = 0.6 + y * 0.1;
            double angle = (y * 2.5) - (tick * 0.18);
            world.spawnParticle(Particle.DUST,
                    center.clone().add(Math.cos(angle) * r, y, Math.sin(angle) * r),
                    2, 0.1, 0.1, 0.1, dust);
        }
        if (activated) {
            world.spawnParticle(Particle.END_ROD, center, 3, 0.5, 0.1, 0.5, 0.02);
        }
    }

    private void broadcast(Location location) {
        String msg = plugin.getMessagesManager().getMessage("lighthouse.events.lighthouse.start-broadcast");
        if (msg == null || msg.isBlank()) return;
        plugin.getTextFormatter().broadcast(msg, Map.of(
                "x", String.valueOf(location.getBlockX()),
                "y", String.valueOf(location.getBlockY()),
                "z", String.valueOf(location.getBlockZ()),
                "name", getName(),
                "type", getType().getDisplayName()
        ));
    }

    private void cancelTask(BukkitTask task) {
        if (task != null) task.cancel();
    }
}
