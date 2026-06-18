package me.imfriendlyy.raveevents.event.list.airdrop;

import me.imfriendlyy.raveevents.RaveEventsPlugin;
import me.imfriendlyy.raveevents.event.RaveEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;

public class AirdropListener implements Listener {

    private final RaveEventsPlugin plugin;

    public AirdropListener(RaveEventsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getClickedBlock() == null) return;

        AirDrop airDrop = getActiveAirDrop();
        if (airDrop == null || !airDrop.isAirDropBlock(event.getClickedBlock())) return;

        Player player = event.getPlayer();

        switch (airDrop.getState()) {
            case CLOSED -> {
                event.setCancelled(true);
                airDrop.onFirstOpen(player);
                player.playSound(player.getLocation(), plugin.getConfigManager().getString("airdrop.opening-sound"), 1f, 1f);
                player.sendMessage(plugin.getTextFormatter().format(
                        plugin.getMessagesManager().getMessage("airdrop.opening-started")));
            }
            case OPENING -> {
                event.setCancelled(true);
                player.sendMessage(plugin.getTextFormatter().format(
                        plugin.getMessagesManager().getMessage("airdrop.still-opening")));
            }
            case OPENED -> {}
        }
    }

    private AirDrop getActiveAirDrop() {
        RaveEvent active = plugin.getEventManager().getActiveEvent();
        return active instanceof AirDrop airDrop ? airDrop : null;
    }
}
