package com.thiagocgo.vornixcassino.utils;

import java.util.UUID;
import org.bukkit.Location;

public class CrateObject {
    private final UUID id;
    private final String crateType;
    private final Location location;

    public CrateObject(UUID id, String crateType, Location location) {
        this.id = id;
        this.crateType = crateType;
        this.location = location;
    }

    public UUID getId() {
        return this.id;
    }

    public String getCrateType() {
        return this.crateType;
    }

    public Location getLocation() {
        return this.location;
    }
}

