package me.deadlight.ezchestshop.utils;

import org.bukkit.NamespacedKey;

/** Stable storage namespace, independent of the renamed plugin and data directory. */
public final class ShopKeys {
    private ShopKeys() {}
    public static NamespacedKey key(String key) {
        return new NamespacedKey("ezchestshop", key);
    }
}
