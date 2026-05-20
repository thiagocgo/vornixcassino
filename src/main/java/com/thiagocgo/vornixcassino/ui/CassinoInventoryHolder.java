package com.thiagocgo.vornixcassino.ui; // <-- ALTERADO PARA UI

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class CassinoInventoryHolder implements InventoryHolder {
    private final String guiType;
    private final int page;
    private final String crateType;

    public CassinoInventoryHolder(String guiType, int page, String crateType) {
        this.guiType = guiType;
        this.page = page;
        this.crateType = crateType != null ? crateType : "";
    }

    public Inventory getInventory() {
        return null;
    }

    public String getGuiType() {
        return this.guiType;
    }

    public int getPage() {
        return this.page;
    }

    public String getCrateType() {
        return this.crateType;
    }
}