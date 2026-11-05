package me.deadlight.ezchestshop.utils;

import kr.gomsv.kokonutCore.api.util.MessageUtil;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.ComponentSerializer;
import org.bukkit.command.CommandSender;

/** Compatibility boundary for the fork's existing Bungee click/hover messages. */
public final class CoreChat {
    private CoreChat() {}
    public static void send(CommandSender recipient, BaseComponent... components) {
        MessageUtil.sendJson(recipient, ComponentSerializer.toString(components));
    }
}