package me.deadlight.ezchestshop.utils;

import io.papermc.paper.event.packet.UncheckedSignChangeEvent;
import io.papermc.paper.math.Position;
import me.deadlight.ezchestshop.EzChestShop;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import java.util.*;

/** The single supported server implementation. No versioned CraftBukkit packages. */
public final class Paper26_3 extends VersionUtils implements Listener {
    public static final Paper26_3 INSTANCE = new Paper26_3();
    private record Visual(UUID viewer, Entity entity) {}
    private final Map<Integer, Visual> visuals = new HashMap<>();
    private final Map<Player, SignMenuFactory.Menu> menus = new HashMap<>();
    private boolean registered;

    private void listen() {
        if (!registered) {
            Bukkit.getPluginManager().registerEvents(this, EzChestShop.getPlugin());
            registered = true;
        }
    }
    private <T extends Entity> T spawn(Player player, Location location, Class<T> type, int id,
                                      java.util.function.Consumer<T> configure) {
        listen();
        destroyEntity(player, id);
        T entity = location.getWorld().spawn(location, type, e -> {
            e.setVisibleByDefault(false);
            e.setPersistent(false);
            e.setInvulnerable(true);
            e.setGravity(false);
            configure.accept(e);
        });
        visuals.put(id, new Visual(player.getUniqueId(), entity));
        player.showEntity(EzChestShop.getPlugin(), entity);
        return entity;
    }
    @Override void destroyEntity(Player player, int id) {
        Visual visual = visuals.remove(id);
        if (visual != null) visual.entity().remove();
    }
    @Override void spawnHologram(Player p, Location loc, String line, int id) {
        spawn(p, loc, TextDisplay.class, id, e -> {
            e.text(LegacyComponentSerializer.legacySection().deserialize(line));
            e.setBillboard(Display.Billboard.CENTER);
            e.setAlignment(TextDisplay.TextAlignment.CENTER);
            e.setDefaultBackground(false);
            e.setShadowed(true);
        });
    }
    @Override void spawnFloatingItem(Player p, Location loc, ItemStack item, int id) {
        spawn(p, loc, ItemDisplay.class, id, e -> {
            e.setItemStack(item.clone());
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GROUND);
            e.setBillboard(Display.Billboard.VERTICAL);
        });
    }
    @Override void renameEntity(Player p, int id, String name) {
        Visual v = visuals.get(id);
        if (v != null && v.entity() instanceof TextDisplay text) {
            text.text(LegacyComponentSerializer.legacySection().deserialize(name));
        }
    }
    @Override void teleportEntity(Player p, int id, Location loc) {
        Visual v = visuals.get(id);
        if (v != null) v.entity().teleport(loc);
    }
    @Override void showOutline(Player p, Block block, int id) {
        spawn(p, block.getLocation().add(0.5, 0, 0.5), Shulker.class, id, e -> {
            e.setInvisible(true); e.setAI(false); e.setSilent(true); e.setGlowing(true);
            e.setCollidable(false);
        });
    }
    @Override void signFactoryListen(SignMenuFactory factory) { listen(); }
    @Override void removeSignMenuFactoryListen(SignMenuFactory factory) { }
    @Override public void injectConnection(Player p) { listen(); }
    @Override public void ejectConnection(Player p) { cleanup(p); }
    @Override void openMenu(SignMenuFactory.Menu menu, Player p) {
        if (!p.isOnline()) return;
        listen();
        Location loc = p.getLocation().getBlock().getLocation();
        loc.setY(Math.min(loc.getY() + 2, p.getWorld().getMaxHeight() - 1));
        menu.setLocation(loc);
        Sign sign = (Sign) Material.OAK_SIGN.createBlockData().createBlockState();
        for (int i = 0; i < 4; i++) {
            String line = i < menu.getText().size() ? menu.getText().get(i) : "";
            sign.getSide(Side.FRONT).line(i, LegacyComponentSerializer.legacyAmpersand().deserialize(line));
        }
        menus.put(p, menu);
        menu.getFactory().getInputs().put(p, menu);
        p.sendBlockChange(loc, sign.getBlockData());
        p.sendBlockUpdate(loc, sign);
        p.openVirtualSign(Position.block(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ()), Side.FRONT);
    }
    @EventHandler public void onSign(UncheckedSignChangeEvent event) {
        Player p = event.getPlayer();
        SignMenuFactory.Menu menu = menus.get(p);
        if (menu == null || event.getSide() != Side.FRONT) return;
        Location loc = menu.getLocation();
        var pos = event.getEditedBlockPosition();
        if (pos.blockX() != loc.getBlockX() || pos.blockY() != loc.getBlockY() || pos.blockZ() != loc.getBlockZ()) return;
        event.setCancelled(true);
        menus.remove(p);
        menu.getFactory().getInputs().remove(p);
        p.sendBlockChange(loc, loc.getBlock().getBlockData());
        boolean success = menu.getResponse().test(p, event.lines().stream()
                .map(PlainTextComponentSerializer.plainText()::serialize).toArray(String[]::new));
        if (!success && menu.isReopenIfFail() && !menu.isForceClose()) {
            Bukkit.getScheduler().runTaskLater(EzChestShop.getPlugin(), () -> menu.open(p), 2L);
        }
    }
    @EventHandler public void onInteract(PlayerInteractEntityEvent event) {
        for (var entry : visuals.entrySet()) {
            if (entry.getValue().entity().equals(event.getRightClicked())) {
                event.setCancelled(true);
                BlockOutline outline = Utils.activeOutlines.get(entry.getKey());
                if (outline != null && outline.player.equals(event.getPlayer())) {
                    outline.hideOutline();
                    Bukkit.getPluginManager().callEvent(new org.bukkit.event.player.PlayerInteractEvent(
                            event.getPlayer(), org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK,
                            event.getPlayer().getInventory().getItemInMainHand(), outline.block,
                            org.bukkit.block.BlockFace.UP, org.bukkit.inventory.EquipmentSlot.HAND));
                }
                return;
            }
        }
    }
    @EventHandler public void onQuit(PlayerQuitEvent event) { cleanup(event.getPlayer()); }
    private void cleanup(Player player) {
        visuals.values().removeIf(v -> {
            if (!v.viewer().equals(player.getUniqueId())) return false;
            v.entity().remove(); return true;
        });
        SignMenuFactory.Menu menu = menus.remove(player);
        if (menu != null) menu.getFactory().getInputs().remove(player);
    }
    public void close() {
        visuals.values().forEach(v -> v.entity().remove());
        visuals.clear();
        menus.forEach((p, m) -> m.getFactory().getInputs().remove(p));
        menus.clear();
    }
}
