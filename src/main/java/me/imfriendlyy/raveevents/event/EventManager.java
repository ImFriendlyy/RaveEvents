package me.imfriendlyy.raveevents.event;

import lombok.Getter;
import me.imfriendlyy.raveevents.RaveEventsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class EventManager {

    private final RaveEventsPlugin plugin;
    private final Map<EventType, List<RaveEvent>> registry = new EnumMap<>(EventType.class);

    @Getter
    private RaveEvent activeEvent;
    private BukkitTask autoStopTask;
    // volatile нужен так как значение читается из асинхронного потока планировщика
    private volatile LocalDate extremeUsedDate;

    public EventManager(RaveEventsPlugin plugin) {
        this.plugin = plugin;
        for (EventType type : EventType.values()) {
            registry.put(type, new ArrayList<>());
        }
    }

    public void register(RaveEvent event) {
        registry.get(event.getType()).add(event);
    }

    public RaveEvent selectEvent(EventType type) {
        List<RaveEvent> pool = registry.get(type);
        if (pool.isEmpty()) return null;
        return pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
    }

    public void startEvent(RaveEvent event) {
        if (activeEvent != null) stopEvent(activeEvent);

        activeEvent = event;
        event.start();

        if (event.getType() == EventType.EXTREME) {
            extremeUsedDate = LocalDate.now(ZoneId.of(
                    plugin.getConfigManager().getString("events.timezone", "Europe/Moscow")
            ));
        }
        plugin.getLogger().info("Event started: " + event.getName() + " (" + event.getType() + ")");

        autoStopTask = Bukkit.getScheduler().runTaskLater(
                plugin,
                () -> stopEvent(event),
                (long) event.getDurationSeconds() * 20L
        );
    }

    public void stopEvent(RaveEvent event) {
        if (autoStopTask != null) {
            autoStopTask.cancel();
            autoStopTask = null;
        }
        if (activeEvent == event) {
            activeEvent = null;
        }
        event.stop();

        plugin.getTextFormatter().broadcast(buildMessage("event-end"), Map.of(
                "type", event.getType().getDisplayName(),
                "name", event.getName()
        ));
        plugin.getLogger().info("Event ended: " + event.getName());
    }

    public boolean isExtremeUsedToday(LocalDate date) {
        return date.equals(extremeUsedDate);
    }

    public boolean hasEventsForType(EventType type) {
        return !registry.get(type).isEmpty();
    }

    public List<RaveEvent> getAllEvents() {
        return registry.values().stream().flatMap(List::stream).toList();
    }

    public RaveEvent getEventById(String id) {
        return getAllEvents().stream().filter(e -> e.getId().equalsIgnoreCase(id)).findFirst().orElse(null);
    }

    public RaveEvent getRandomEvent() {
        List<RaveEvent> all = getAllEvents();
        if (all.isEmpty()) return null;
        return all.get(ThreadLocalRandom.current().nextInt(all.size()));
    }

    private String buildMessage(String key) {
        return plugin.getMessagesManager().getMessage(key);
    }
}
