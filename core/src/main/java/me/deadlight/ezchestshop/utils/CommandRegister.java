package me.deadlight.ezchestshop.utils;

import me.deadlight.ezchestshop.EzChestShop;
import me.deadlight.ezchestshop.utils.exceptions.CommandFetchException;
import org.bukkit.Server;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import java.util.List;

public class CommandRegister {
    public boolean registerCommandAlias(Command command, String alias) throws CommandFetchException {
        if (command == null) return false;
        getCommandMap(EzChestShop.getPlugin().getServer()).getKnownCommands().put(alias, command);
        command.setAliases(List.of(alias));
        return true;
    }
    public static CommandMap getCommandMap(Server server) {
        return server.getCommandMap();
    }
}