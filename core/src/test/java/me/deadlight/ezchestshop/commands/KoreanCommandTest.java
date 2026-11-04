package me.deadlight.ezchestshop.commands;

import org.junit.Test;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

public class KoreanCommandTest {
    private String[] execute(KoreanCommand.Kind kind, String... args) {
        AtomicReference<String[]> received = new AtomicReference<>();
        var handler = new KoreanCommand((sender, command, label, normalized) -> {
            received.set(normalized); return true;
        }, (sender, command, label, normalized) -> List.of(), kind);
        assertTrue(handler.onCommand(null, null, "상점", args));
        return received.get();
    }
    @Test public void koreanShopSyntaxKeepsPrices() {
        assertArrayEquals(new String[]{"create", "100", "50"}, execute(KoreanCommand.Kind.SHOP, "생성", "100", "50"));
        assertArrayEquals(new String[]{"settings", "paste", "toggle-buying,admins"},
                execute(KoreanCommand.Kind.SHOP, "설정", "붙여넣기", "구매차단,관리자"));
    }
    @Test public void nicknamesAreNotTranslated() {
        assertArrayEquals(new String[]{"transfer-ownership", "삭제", "-confirm"},
                execute(KoreanCommand.Kind.ADMIN, "소유권이전", "삭제", "-확인"));
        assertArrayEquals(new String[]{"settings", "admins", "add", "추가"},
                execute(KoreanCommand.Kind.SHOP, "설정", "관리자", "추가", "추가"));
    }
    @Test public void executableCommandPayloadIsNotTranslated() {
        assertArrayEquals(new String[]{"shop-commands", "W:world,X:0,Y:64,Z:0", "BUY", "none", "add", "/tell", "삭제", "위"},
                execute(KoreanCommand.Kind.ADMIN, "명령설정", "W:world,X:0,Y:64,Z:0", "구매", "없음", "추가", "/tell", "삭제", "위"));
    }
    @Test public void koreanProfitCommandsAndConfirmation() {
        assertArrayEquals(new String[]{"clear", "-confirm"}, execute(KoreanCommand.Kind.PROFITS, "초기화", "-확인"));
        assertArrayEquals(new String[]{"p", "2"}, execute(KoreanCommand.Kind.PROFITS, "페이지", "2"));
    }
    @Test public void completionFiltersKoreanPrefix() {
        var handler = new KoreanCommand((s, c, l, a) -> true,
                (s, c, l, a) -> List.of("create", "settings", "remove"), KoreanCommand.Kind.SHOP);
        assertEquals(List.of("설정"), handler.onTabComplete(null, null, "상점", new String[]{"설"}));
    }
}
