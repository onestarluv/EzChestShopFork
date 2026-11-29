package me.deadlight.ezchestshop.integrations;

import me.deadlight.ezchestshop.EzChestShop;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;
import java.lang.reflect.Method;
import java.util.*;

/** Optional link to the actual Kokonut-Core ServerNicknameUtil API, without bundling the core. */
public final class KokonutNames {
    private static Method findUuid;
    private static Method findNickname;
    private record CachedNickname(String value, long expiresAt) {}
    private static final Map<UUID, CachedNickname> nicknames = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Set<UUID> refreshing = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private KokonutNames() {}

    public static void initialize() {
        Plugin core = Bukkit.getPluginManager().getPlugin("Kokonut-Core");
        if (core == null) core = Bukkit.getPluginManager().getPlugin("kokonut_core");
        if (core == null || !core.isEnabled()) return;
        try {
            Class<?> api = Class.forName("kr.gomsv.kokonutCore.api.util.ServerNicknameUtil", true,
                    core.getClass().getClassLoader());
            findUuid = api.getMethod("findUuidByIdentifier", String.class);
            findNickname = api.getMethod("findNicknameByUuid", UUID.class);
            EzChestShop.getPlugin().getLogger().info("Kokonut-Core 별명 입력 연동을 활성화했습니다.");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Kokonut-Core의 별명 API를 찾을 수 없습니다. 코어 버전을 확인하십시오.", e);
        }
    }
    @SuppressWarnings("unchecked")
    public static Optional<OfflinePlayer> resolve(String identifier) {
        if (identifier == null || identifier.isBlank()) return Optional.empty();
        String input = identifier.trim();
        if (findUuid != null) {
            try {
                Optional<UUID> id = (Optional<UUID>) findUuid.invoke(null, input);
                if (id.isPresent()) return Optional.of(Bukkit.getOfflinePlayer(id.get()));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("별명 조회에 실패했습니다.", e);
            }
        }
        var online = Bukkit.getPlayerExact(input);
        if (online != null) return Optional.of(online);
        return Optional.ofNullable(Bukkit.getOfflinePlayerIfCached(input));
    }
    @SuppressWarnings("unchecked")
    public static List<String> completions(String prefix) {
        Set<String> names = new TreeSet<>();
        for (var player : Bukkit.getOnlinePlayers()) {
            names.add(player.getName());
            if (findNickname != null) {
                UUID uuid = player.getUniqueId();
                CachedNickname cached = nicknames.get(uuid);
                if (cached != null && cached.value() != null) names.add(cached.value());
                if ((cached == null || cached.expiresAt() < System.currentTimeMillis()) && refreshing.add(uuid)) {
                    Bukkit.getScheduler().runTaskAsynchronously(EzChestShop.getPlugin(), () -> {
                        try {
                            String value = ((Optional<String>) findNickname.invoke(null, uuid)).orElse(null);
                            nicknames.put(uuid, new CachedNickname(value, System.currentTimeMillis() + 15_000));
                        } catch (ReflectiveOperationException e) {
                            EzChestShop.getPlugin().getLogger().log(java.util.logging.Level.WARNING, "별명 자동완성을 갱신하지 못했습니다.", e);
                        } finally { refreshing.remove(uuid); }
                    });
                }
            }
        }
        return names.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))).toList();
    }
}
