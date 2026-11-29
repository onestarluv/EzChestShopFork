package me.deadlight.ezchestshop.listeners;

import me.deadlight.ezchestshop.data.LanguageManager;
import me.deadlight.ezchestshop.data.ShopContainer;
import me.deadlight.ezchestshop.EzChestShop;
import me.deadlight.ezchestshop.guis.SettingsGUI;
import me.deadlight.ezchestshop.utils.objects.ChatWaitObject;
import me.deadlight.ezchestshop.utils.Utils;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

public class ChatListener implements Listener {

    public static java.util.concurrent.ConcurrentHashMap<UUID, ChatWaitObject> chatmap = new java.util.concurrent.ConcurrentHashMap<>();
    public static LanguageManager lm = new LanguageManager();
    public static void updateLM(LanguageManager languageManager) {
        ChatListener.lm = languageManager;
    }

    @EventHandler
    public void onAsyncChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        ChatWaitObject wait = chatmap.remove(player.getUniqueId());
        if (wait == null) return;
        event.setCancelled(true);
        // Chat is asynchronous: resolve the nickname here, then mutate the chest on the server thread.
        final OfflinePlayer target;
        try {
            target = me.deadlight.ezchestshop.integrations.KokonutNames.resolve(event.getMessage()).orElse(null);
        } catch (RuntimeException e) {
            EzChestShop.getPlugin().getLogger().log(java.util.logging.Level.SEVERE, "별명 조회에 실패했습니다.", e);
            EzChestShop.getScheduler().scheduleSyncDelayedTask(() -> kr.gomsv.kokonutCore.api.util.MessageUtil.send(player, "§c별명을 조회하지 못했습니다. 잠시 후 다시 시도하십시오."), 0);
            return;
        }
        EzChestShop.getScheduler().scheduleSyncDelayedTask(() -> {
            if (!player.isOnline() || wait.containerBlock == null) return;
            if (target == null) {
                kr.gomsv.kokonutCore.api.util.MessageUtil.send(player, lm.noPlayer()); return;
            }
            if (!(wait.containerBlock.getState() instanceof TileState state)) return;
            String owner = state.getPersistentDataContainer().get(me.deadlight.ezchestshop.utils.ShopKeys.key("owner"), PersistentDataType.STRING);
            if (!player.getUniqueId().toString().equals(owner) && !player.hasPermission("ecs.admin")) {
                kr.gomsv.kokonutCore.api.util.MessageUtil.send(player, lm.notOwner()); return;
            }
            if (target.getUniqueId().toString().equals(owner)) {
                kr.gomsv.kokonutCore.api.util.MessageUtil.send(player, lm.selfAdmin()); return;
            }
            if (wait.type.equalsIgnoreCase("add")) addThePlayer(target, wait.containerBlock, player);
            else removeThePlayer(target, wait.containerBlock, player);
            new SettingsGUI().showGUI(player, wait.containerBlock, false);
        }, 0);
    }

    public void addThePlayer(OfflinePlayer answer, Block chest, Player player) {

        UUID answerUUID = answer.getUniqueId();
        List<UUID> admins = Utils.getAdminsList(((TileState)chest.getState()).getPersistentDataContainer());
        if (!admins.contains(answerUUID)) {

            admins.add(answerUUID);
            String adminsString = convertListUUIDtoString(admins);
            TileState state = ((TileState)chest.getState());
            PersistentDataContainer data = state.getPersistentDataContainer();
            data.set(me.deadlight.ezchestshop.utils.ShopKeys.key("admins"), PersistentDataType.STRING, adminsString);
            state.update();
            ShopContainer.getShopSettings(chest.getLocation()).setAdmins(adminsString);
            kr.gomsv.kokonutCore.api.util.MessageUtil.send(player, lm.sucAdminAdded(answer.getName()));


        } else {
            kr.gomsv.kokonutCore.api.util.MessageUtil.send(player, lm.alreadyAdmin());
        }
    }


    public void removeThePlayer(OfflinePlayer answer, Block chest, Player player) {
        UUID answerUUID = answer.getUniqueId();
        List<UUID> admins = Utils.getAdminsList(((TileState)chest.getState()).getPersistentDataContainer());
        if (admins.contains(answerUUID)) {

            TileState state = ((TileState)chest.getState());
            admins.remove(answerUUID);
            if (admins.size() == 0) {
                PersistentDataContainer data = state.getPersistentDataContainer();
                data.set(me.deadlight.ezchestshop.utils.ShopKeys.key("admins"), PersistentDataType.STRING, "none");
                state.update();
                ShopContainer.getShopSettings(chest.getLocation()).setAdmins("none");
                kr.gomsv.kokonutCore.api.util.MessageUtil.send(player, lm.sucAdminRemoved(answer.getName()));
                return;
            }
            String adminsString = convertListUUIDtoString(admins);
            PersistentDataContainer data = state.getPersistentDataContainer();
            data.set(me.deadlight.ezchestshop.utils.ShopKeys.key("admins"), PersistentDataType.STRING, adminsString);
            state.update();
            ShopContainer.getShopSettings(chest.getLocation()).setAdmins(adminsString);
            kr.gomsv.kokonutCore.api.util.MessageUtil.send(player, lm.sucAdminRemoved(answer.getName()));

        } else {
            kr.gomsv.kokonutCore.api.util.MessageUtil.send(player, lm.notInAdminList());
        }
    }





    public String convertListUUIDtoString(List<UUID> uuidList) {
        StringBuilder finalString = new StringBuilder();
        boolean first = false;
        if (uuidList.size() == 0) {
            return "none";
        }
        for (UUID uuid : uuidList) {
            if (first) {

                finalString.append("@").append(uuid.toString());

            } else {
                first = true;
                finalString = new StringBuilder(uuid.toString());
            }
        }
        //if there is no admins, then set the string to none
        if (finalString.toString().equalsIgnoreCase("")) {
            finalString = new StringBuilder("none");
        }
        return finalString.toString();
    }





}

