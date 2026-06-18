package me.imfriendlyy.raveevents.event;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.bukkit.Location;

@Getter
@Setter
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class RaveEvent {

    private final String id;
    private final String name;
    private final EventType type;
    private final int durationSeconds;
    private Location location;

    private boolean active;

    public abstract void onStart();

    public abstract void onEnd();

    public final void start() {
        active = true;
        onStart();
    }

    public final void stop() {
        active = false;
        onEnd();
    }
}
