package net.superelite.profile.utils;

import org.bukkit.inventory.InventoryView;

public final class InventoryTitles {

    private InventoryTitles() {
    }

    public static String plain(InventoryView view) {
        if (view == null) {
            return "";
        }
        String legacy = view.getTitle();
        if (legacy == null) {
            legacy = "";
        }
        return legacy.replaceAll("§.", "").trim();
    }
}