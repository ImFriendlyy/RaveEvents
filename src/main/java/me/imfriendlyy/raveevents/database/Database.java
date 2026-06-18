package me.imfriendlyy.raveevents.database;

import java.sql.SQLException;
import java.util.UUID;

public interface Database {

    void init() throws SQLException;

    int getEventCount(UUID uuid);

    void incrementEventCount(UUID uuid);

    void setEventCount(UUID uuid, int count);

    void close();
}
