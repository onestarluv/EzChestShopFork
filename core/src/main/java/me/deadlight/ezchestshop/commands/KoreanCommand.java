package me.deadlight.ezchestshop.commands;

import org.bukkit.command.*;
import java.util.*;

/** Translates command syntax only; player names, prices and executable command payloads stay intact. */
public final class KoreanCommand implements CommandExecutor, TabCompleter {
    public enum Kind { SHOP, ADMIN, PROFITS }
    private static final Map<String, String> WORDS = Map.ofEntries(
            Map.entry("create", "생성"), Map.entry("remove", "삭제"), Map.entry("settings", "설정"),
            Map.entry("version", "버전"), Map.entry("emptyshops", "빈상점"), Map.entry("help", "도움말"),
            Map.entry("copy", "복사"), Map.entry("paste", "붙여넣기"), Map.entry("admins", "관리자"),
            Map.entry("toggle-message", "거래알림"), Map.entry("toggle-buying", "구매차단"),
            Map.entry("toggle-selling", "판매차단"), Map.entry("toggle-shared-income", "수익공유"),
            Map.entry("change-rotation", "방향"), Map.entry("buyprice", "구매가격"), Map.entry("sellprice", "판매가격"),
            Map.entry("add", "추가"), Map.entry("list", "목록"), Map.entry("clear", "초기화"),
            Map.entry("reload", "새로고침"), Map.entry("transfer-ownership", "소유권이전"),
            Map.entry("configure-guis", "화면설정"), Map.entry("shop-commands", "명령설정"), Map.entry("debug", "진단"),
            Map.entry("p", "페이지"), Map.entry("-confirm", "-확인"), Map.entry("edit", "수정"),
            Map.entry("move", "이동"), Map.entry("none", "없음"), Map.entry("up", "위"), Map.entry("down", "아래"),
            Map.entry("north", "북쪽"), Map.entry("east", "동쪽"), Map.entry("south", "남쪽"), Map.entry("west", "서쪽"),
            Map.entry("BUY", "구매"), Map.entry("SELL", "판매"), Map.entry("OPEN", "열기"),
            Map.entry("[BuyPrice]", "[구매가격]"), Map.entry("[SellPrice]", "[판매가격]"),
            Map.entry("[option]", "[옵션]"), Map.entry("[index]", "[번호]"), Map.entry("[command]", "[명령어]"));
    private final CommandExecutor executor;
    private final TabCompleter completer;
    private final Kind kind;

    public KoreanCommand(CommandExecutor executor, TabCompleter completer, Kind kind) {
        this.executor = executor; this.completer = completer; this.kind = kind;
    }
    public static String korean(String word) { return WORDS.getOrDefault(word, word); }
    private static String internal(String word) {
        return WORDS.entrySet().stream().filter(e -> e.getValue().equals(word))
                .map(Map.Entry::getKey).findFirst().orElse(word);
    }
    private boolean syntax(String[] args, int i) {
        if (i == 0) return true;
        String first = internal(args[0]);
        if (kind == Kind.PROFITS) return first.equals("clear") && i == 1;
        if (kind == Kind.SHOP && first.equals("settings")) {
            if (i == 1) return true;
            if (i == 2) return Set.of("admins", "change-rotation", "paste").contains(internal(args[1]));
            return i == 3 && internal(args[1]).equals("transfer-ownership");
        }
        if (kind == Kind.ADMIN) {
            if (first.equals("transfer-ownership")) return i == 2;
            if (first.equals("shop-commands")) return i == 2 || i == 3 || i == 4 || (i == 6 && internal(args[4]).equals("move"));
        }
        return false;
    }
    private boolean isPlayerArgument(String[] args) {
        if (kind == Kind.ADMIN && args.length == 2 && internal(args[0]).equals("transfer-ownership")) return true;
        return kind == Kind.SHOP && args.length == 4 && internal(args[0]).equals("settings")
                && internal(args[1]).equals("admins") && Set.of("add", "remove").contains(internal(args[2]));
    }
    private String[] normalize(String[] args) {
        String[] result = args.clone();
        for (int i = 0; i < args.length; i++) {
            if (syntax(args, i)) result[i] = Arrays.stream(args[i].split(",", -1))
                    .map(KoreanCommand::internal).collect(java.util.stream.Collectors.joining(","));
        }
        return result;
    }
    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        executor.onCommand(sender, command, label, normalize(args));
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) return List.of();
        if (isPlayerArgument(args)) return me.deadlight.ezchestshop.integrations.KokonutNames.completions(args[args.length - 1]);
        String[] normalized = normalize(args);
        boolean translate = syntax(args, args.length - 1);
        if (translate) normalized[normalized.length - 1] = "";
        List<String> choices = completer.onTabComplete(sender, command, label, normalized);
        if (choices == null || !translate) return choices;
        String prefix = args[args.length - 1];
        return choices.stream().map(s -> Arrays.stream(s.split(",", -1)).map(KoreanCommand::korean)
                        .collect(java.util.stream.Collectors.joining(",")))
                .filter(s -> s.startsWith(prefix)).toList();
    }
}
