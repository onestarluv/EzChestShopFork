package me.deadlight.ezchestshop.commands;

import me.deadlight.ezchestshop.data.Config;
import me.deadlight.ezchestshop.utils.ShopKeys;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public class StorageMigrationTest {
    @Test public void renamingPluginPreservesExistingChestKeys() {
        assertEquals("ezchestshop:owner", ShopKeys.key("owner").toString());
        assertEquals("ezchestshop:admins", ShopKeys.key("admins").toString());
    }
    @Test public void languageMigrationPreservesCustomDisplayLines() {
        var config = new YamlConfiguration();
        config.set("language", "Locale_EN");
        String oldDefault = "<buy>&fBuy: &a%buy% %currency%</buy><separator> &f| </separator><sell>&fSell: &c%sell% %currency%</sell>";
        config.set("shops.hologram.holo-structure", List.of("내 상점 문구", oldDefault, "[item]"));
        assertTrue(Config.localizeDefaults(config));
        assertEquals("Locale_KO", config.getString("language"));
        var lines = config.getStringList("shops.hologram.holo-structure");
        assertEquals("내 상점 문구", lines.get(0));
        assertTrue(lines.get(1).contains("구매:"));
        assertEquals("[item]", lines.get(2));
        assertFalse(Config.localizeDefaults(config));
    }
}
