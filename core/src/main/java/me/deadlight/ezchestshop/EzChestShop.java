package me.deadlight.ezchestshop;
import com.github.Anon8281.universalScheduler.UniversalScheduler;
import com.github.Anon8281.universalScheduler.scheduling.schedulers.TaskScheduler;
import me.deadlight.ezchestshop.commands.CommandCheckProfits;
import me.deadlight.ezchestshop.commands.EcsAdmin;
import me.deadlight.ezchestshop.commands.MainCommands;
import me.deadlight.ezchestshop.data.Config;
import me.deadlight.ezchestshop.data.DatabaseManager;
import me.deadlight.ezchestshop.data.gui.GuiData;
import me.deadlight.ezchestshop.data.LanguageManager;
import me.deadlight.ezchestshop.data.ShopContainer;
import me.deadlight.ezchestshop.listeners.*;
import me.deadlight.ezchestshop.tasks.LoadedChunksTask;
import me.deadlight.ezchestshop.utils.*;
import me.deadlight.ezchestshop.utils.exceptions.CommandFetchException;
import me.deadlight.ezchestshop.utils.objects.EzShop;
import me.deadlight.ezchestshop.utils.worldguard.FlagRegistry;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;

public final class EzChestShop extends JavaPlugin {

    private static EzChestShop plugin;

    private static Economy econ = null;
    public static boolean economyPluginFound = true;

    public static boolean worldguard = false;

    private static TaskScheduler scheduler;

    /**
     * Get the scheduler of the plugin
     */
    public static TaskScheduler getScheduler() {
        return scheduler;
    }

    @Override
    public void onLoad() {
        // Adds Custom Flags to WorldGuard!
        if (getServer().getPluginManager().getPlugin("WorldGuard") != null) {
            worldguard = true;
            FlagRegistry.onLoad();
        }
    }

    @Override
    public void onEnable() {

        plugin = this;
        if (!Bukkit.getMinecraftVersion().equals("26.3")) {
            getLogger().severe("이 플러그인은 Paper 26.3에서만 실행할 수 있습니다.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        scheduler = UniversalScheduler.getScheduler(this);
        logConsole("&c[&ekokonut_chestshop&c] &a상점 플러그인 시작 - 버전 " + this.getDescription().getVersion());
        saveDefaultConfig();

        try {
            Config.checkForConfigYMLupdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
        Config.loadConfig();

        // load database
        if (Config.database_type != null) {
            Utils.recognizeDatabase();
        } else {
            logConsole(
                    "&c[&ekokonut_chestshop&c] &cconfig.yml의 데이터베이스 종류가 올바르지 않아 플러그인을 종료합니다.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        economyPluginFound = setupEconomy();
        if (!economyPluginFound) {
            Config.useXP = true;
            logConsole(
            "&c[&ekokonut_chestshop&c] &4Vault 또는 경제 플러그인이 없어 경험치 경제로 전환합니다. " +
                "&e화폐 거래를 사용하려면 Vault와 경제 플러그인을 설치하십시오.");
//            Bukkit.getPluginManager().disablePlugin(this);
//            return;
        }


        LanguageManager.loadLanguages();
        try {
            LanguageManager.checkForLanguagesYMLupdate();
        } catch (IOException e) {
            e.printStackTrace();
        }

        GuiData.loadGuiData();
        try {
            GuiData.checkForGuiDataYMLupdate();
        } catch (IOException e) {
            e.printStackTrace();
        }

        me.deadlight.ezchestshop.integrations.KokonutNames.initialize();
        registerListeners();
        registerCommands();
        registerTabCompleters();
        // metrics
        Metrics metrics = new Metrics(this, 10756);
        metrics.addCustomChart(new Metrics.SimplePie("database_type", () -> {
            return Config.database_type.toString();
        }));
        metrics.addCustomChart(new Metrics.SimplePie("language", () -> {
            return Config.language;
        }));

        metrics.addCustomChart(new Metrics.SingleLineChart("total_shops", new Callable<Integer>() {
            @Override
            public Integer call() throws Exception {
                // (This is useless as there is already a player chart by default.)
                return ShopContainer.getShops().size();
            }
        }));
        metrics.addCustomChart(new Metrics.AdvancedPie("materials_used", new Callable<Map<String, Integer>>() {
            @Override
            public Map<String, Integer> call() throws Exception {
                Map<String, Integer> valueMap = new HashMap<>();
               for (EzShop shop : ShopContainer.getShops()) {
                        String itemMaterial = shop.getShopItem().getType().toString();
                        if (valueMap.containsKey(itemMaterial)) {
                            valueMap.put(itemMaterial, valueMap.get(itemMaterial) + 1);
                        } else {
                            valueMap.put(itemMaterial, 1);
                        }
                    }
                return valueMap;
            }

        }));
        metrics.addCustomChart(new Metrics.AdvancedPie("rotation_used", new Callable<Map<String, Integer>>() {
            @Override
            public Map<String, Integer> call() throws Exception {
                Map<String, Integer> valueMap = new HashMap<>();
                for (EzShop shop : ShopContainer.getShops()) {
                    String rotation = shop.getSettings().getRotation();
                    if (valueMap.containsKey(rotation)) {
                        valueMap.put(rotation, valueMap.get(rotation) + 1);
                    } else {
                        valueMap.put(rotation, 1);
                    }
                }

                return valueMap;
            }

        }));
        metrics.addCustomChart(new Metrics.AdvancedPie("is_admin_shop", new Callable<Map<String, Integer>>() {
            @Override
            public Map<String, Integer> call() throws Exception {
                Map<String, Integer> valueMap = new HashMap<>();
                for (EzShop shop : ShopContainer.getShops()) {
                    boolean adminshop = shop.getSettings().isAdminshop();
                    if (valueMap.containsKey(String.valueOf(adminshop))) {
                        valueMap.put(String.valueOf(adminshop), valueMap.get(String.valueOf(adminshop)) + 1);
                    } else {
                        valueMap.put(String.valueOf(adminshop), 1);
                    }
                }

                return valueMap;
            }

        }));

        metrics.addCustomChart(new Metrics.AdvancedPie("disabled_buy_count", new Callable<Map<String, Integer>>() {
            @Override
            public Map<String, Integer> call() throws Exception {
                Map<String, Integer> valueMap = new HashMap<>();
                for (EzShop shop : ShopContainer.getShops()) {
                    boolean disabledBuy = shop.getSettings().isDbuy();
                    if (valueMap.containsKey(String.valueOf(disabledBuy))) {
                        valueMap.put(String.valueOf(disabledBuy), valueMap.get(String.valueOf(disabledBuy)) + 1);
                    } else {
                        valueMap.put(String.valueOf(disabledBuy), 1);
                    }
                }

                return valueMap;
            }

        }));

        metrics.addCustomChart(new Metrics.AdvancedPie("disabled_sell_count", new Callable<Map<String, Integer>>() {
            @Override
            public Map<String, Integer> call() throws Exception {
                Map<String, Integer> valueMap = new HashMap<>();
                for (EzShop shop : ShopContainer.getShops()) {
                    boolean disabledSell = shop.getSettings().isDsell();
                    if (valueMap.containsKey(String.valueOf(disabledSell))) {
                        valueMap.put(String.valueOf(disabledSell), valueMap.get(String.valueOf(disabledSell)) + 1);
                    } else {
                        valueMap.put(String.valueOf(disabledSell), 1);
                    }
                }

                return valueMap;
            }

        }));

        metrics.addCustomChart(new Metrics.AdvancedPie("message_toggle_count", new Callable<Map<String, Integer>>() {
            @Override
            public Map<String, Integer> call() throws Exception {
                Map<String, Integer> valueMap = new HashMap<>();
                for (EzShop shop : ShopContainer.getShops()) {
                    boolean messageToggle = shop.getSettings().isMsgtoggle();
                    if (valueMap.containsKey(String.valueOf(messageToggle))) {
                        valueMap.put(String.valueOf(messageToggle), valueMap.get(String.valueOf(messageToggle)) + 1);
                    } else {
                        valueMap.put(String.valueOf(messageToggle), 1);
                    }
                }

                return valueMap;
            }

        }));

        metrics.addCustomChart(new Metrics.AdvancedPie("shared_income_count", new Callable<Map<String, Integer>>() {
            @Override
            public Map<String, Integer> call() throws Exception {
                Map<String, Integer> valueMap = new HashMap<>();
                for (EzShop shop : ShopContainer.getShops()) {
                    boolean sharedIncome = shop.getSettings().isShareincome();
                    if (valueMap.containsKey(String.valueOf(sharedIncome))) {
                        valueMap.put(String.valueOf(sharedIncome), valueMap.get(String.valueOf(sharedIncome)) + 1);
                    } else {
                        valueMap.put(String.valueOf(sharedIncome), 1);
                    }
                }

                return valueMap;
            }

        }));

        ShopContainer.queryShopsToMemory();
        ShopContainer.startSqlQueueTask();
        if (Config.check_for_removed_shops) {
            LoadedChunksTask.startTask();
        }

        GuiLayoutChecker checker = new GuiLayoutChecker();
        checker.check();
    }

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new ChestOpeningListener(), this);
        getServer().getPluginManager().registerEvents(new BlockBreakListener(), this);
        getServer().getPluginManager().registerEvents(new BlockPlaceListener(), this);
        getServer().getPluginManager().registerEvents(new PlayerTransactionListener(), this);
        getServer().getPluginManager().registerEvents(new ChatListener(), this);
        getServer().getPluginManager().registerEvents(new BlockPistonExtendListener(), this);
        getServer().getPluginManager().registerEvents(new CommandCheckProfits(), this);
        getServer().getPluginManager().registerEvents(new GuiLayoutChecker(), this);
        getServer().getPluginManager().registerEvents(new PlayerJoinListener(), this);
        getServer().getPluginManager().registerEvents(new ChestShopBreakPrevention(), this);
        // Add Config check over here, to change the Shop display varient.
        // PlayerLooking is less laggy but probably harder to spot.
        if (Config.holodistancing) {
            getServer().getPluginManager().registerEvents(new PlayerCloseToChestListener(), this);
        } else {
            getServer().getPluginManager().registerEvents(new PlayerLookingAtChestShop(), this);
            getServer().getPluginManager().registerEvents(new PlayerLeavingListener(), this);
        }

    }

    private void registerCommands() {
        MainCommands shop = new MainCommands();
        EcsAdmin admin = new EcsAdmin();
        CommandCheckProfits profits = new CommandCheckProfits();
        registerKoreanCommand("상점", shop, shop, me.deadlight.ezchestshop.commands.KoreanCommand.Kind.SHOP);
        registerKoreanCommand("상점관리", admin, admin, me.deadlight.ezchestshop.commands.KoreanCommand.Kind.ADMIN);
        registerKoreanCommand("상점수익", profits, profits, me.deadlight.ezchestshop.commands.KoreanCommand.Kind.PROFITS);
    }
    private void registerKoreanCommand(String name, org.bukkit.command.CommandExecutor executor,
                                       org.bukkit.command.TabCompleter completer,
                                       me.deadlight.ezchestshop.commands.KoreanCommand.Kind kind) {
        var handler = new me.deadlight.ezchestshop.commands.KoreanCommand(executor, completer, kind);
        var command = java.util.Objects.requireNonNull(getCommand(name), name);
        command.setExecutor(handler);
        command.setTabCompleter(handler);
    }
    private void registerTabCompleters() { /* 함께 등록됩니다. */ }

    @Override
    public void onDisable() {
        Paper26_3.INSTANCE.close();
        if(scheduler != null)
            scheduler.cancelTasks();
        logConsole("&c[&ekokonut_chestshop&c] &b남은 상점 변경 사항을 저장합니다...");
        ShopContainer.saveSqlQueueCache();

        getDatabase().disconnect();

        logConsole("&c[&ekokonut_chestshop&c] &a완료했습니다.");

        try {
            for (Object object : Utils.onlinePackets) {

                if (object instanceof ASHologram) {
                    ASHologram hologram = (ASHologram) object;
                    hologram.destroy();
                    continue;
                }
                if (object instanceof FloatingItem) {
                    FloatingItem floatingItem = (FloatingItem) object;
                    floatingItem.destroy();
                }

            }
        } catch (Exception ignored) {

        }

        try {
            for (BlockOutline outline : Utils.activeOutlines.values()) {
                outline.hideOutline();
            }

            Utils.activeOutlines.clear();
            Utils.enabledOutlines.clear();

        } catch (Exception ignored) {

        }

        logConsole("&c[&ekokonut_chestshop&c] &4플러그인을 종료했습니다.");

    }

    public static EzChestShop getPlugin() {
        return plugin;
    }

    public static void logConsole(String str) {
        kr.gomsv.kokonutCore.api.util.MessageUtil.send(EzChestShop.getPlugin().getServer().getConsoleSender(), Utils.colorify(str));
    }

    public static void logDebug(String str) {
        if (Config.debug_logging)
            kr.gomsv.kokonutCore.api.util.MessageUtil.send(EzChestShop.getPlugin().getServer().getConsoleSender(), "[Ecs-Debug] " + Utils.colorify(str));
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            return false;
        }
        econ = rsp.getProvider();
        return econ != null;
    }

    public static Economy getEconomy() {
        return econ;
    }

    public DatabaseManager getDatabase() {
        return Utils.databaseManager;
    }

}
