package me.deadlight.ezchestshop.utils;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import java.io.*;
import java.nio.file.*;

/** Offline XP access uses Mojang NBT; online balances always use the live player. */
final class OfflinePlayer26_3 extends ImprovedOfflinePlayer {
    private Path file;
    private Object data;
    OfflinePlayer26_3() {}
    OfflinePlayer26_3(OfflinePlayer player) { super(player); }
    @Override public ImprovedOfflinePlayer fromOfflinePlayer(OfflinePlayer p) { return new OfflinePlayer26_3(p); }
    private Object invoke(String method, Class<?>[] types, Object... args) {
        if (data == null) throw new IllegalStateException("Player data is unavailable: " + player.getUniqueId());
        try { return data.getClass().getMethod(method, types).invoke(data, args); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("Cannot access player XP", e); }
    }
    @Override public boolean loadPlayerData() {
        try {
            for (var world : Bukkit.getWorlds()) {
                Path candidate = world.getWorldFolder().toPath().resolve("playerdata").resolve(player.getUniqueId() + ".dat");
                if (!Files.exists(candidate)) continue;
                Class<?> accounter = Class.forName("net.minecraft.nbt.NbtAccounter");
                try (InputStream in = Files.newInputStream(candidate)) {
                    data = Class.forName("net.minecraft.nbt.NbtIo").getMethod("readCompressed", InputStream.class, accounter)
                            .invoke(null, in, accounter.getMethod("unlimitedHeap").invoke(null));
                }
                file = candidate;
                return true;
            }
        } catch (Exception e) { throw new IllegalStateException("Cannot read offline player data", e); }
        return false;
    }
    @Override public boolean savePlayerData() {
        if (isOnline) return true;
        if (!exists || data == null) return false;
        Path temporary = null;
        try {
            temporary = Files.createTempFile(file.getParent(), "ecs-xp-", ".dat");
            try (OutputStream out = Files.newOutputStream(temporary)) {
                Class.forName("net.minecraft.nbt.NbtIo").getMethod("writeCompressed", data.getClass(), OutputStream.class)
                        .invoke(null, data, out);
            }
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (Exception e) { throw new IllegalStateException("Cannot save offline player data", e); }
        finally { if (temporary != null) try { Files.deleteIfExists(temporary); } catch (IOException ignored) {} }
    }
    @Override public int getLevel() {
        return isOnline ? player.getPlayer().getLevel() : (int) invoke("getIntOr", new Class<?>[]{String.class, int.class}, "XpLevel", 0);
    }
    @Override public void setLevel(int value) {
        if (isOnline) player.getPlayer().setLevel(value);
        else invoke("putInt", new Class<?>[]{String.class, int.class}, "XpLevel", value);
    }
    @Override public float getExp() {
        return isOnline ? player.getPlayer().getExp() : (float) invoke("getFloatOr", new Class<?>[]{String.class, float.class}, "XpP", 0f);
    }
    @Override public void setExp(float value) {
        if (isOnline) player.getPlayer().setExp(value);
        else invoke("putFloat", new Class<?>[]{String.class, float.class}, "XpP", value);
    }
    @Override public int getExpToLevel() { return XPEconomy.getRequiredPointsToLevelUp(getLevel()); }
}
