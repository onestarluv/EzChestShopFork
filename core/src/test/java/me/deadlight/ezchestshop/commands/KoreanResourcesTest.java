package me.deadlight.ezchestshop.commands;

import org.junit.Test;
import org.yaml.snakeyaml.Yaml;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.Assert.*;

public class KoreanResourcesTest {
    private Map<String, Object> resource(String path) throws Exception {
        try (var reader = Files.newBufferedReader(Path.of("src/main/resources", path), StandardCharsets.UTF_8)) {
            return new Yaml().load(reader);
        }
    }
    @Test public void everyLiteralLanguageLookupExists() throws Exception {
        Map<String, Object> language = resource("translations/Locale_KO.yml");
        String source = Files.readString(Path.of("src/main/java/me/deadlight/ezchestshop/data/LanguageManager.java"));
        var matcher = Pattern.compile("get(?:String|List)\\(\"([^\"]+)\"\\)").matcher(source);
        int checked = 0;
        while (matcher.find()) {
            Object value = language;
            for (String segment : matcher.group(1).split("\\.")) value = value instanceof Map<?, ?> map ? map.get(segment) : null;
            assertNotNull("한국어 메시지 누락: " + matcher.group(1), value);
            checked++;
        }
        assertTrue(checked > 80);
        try (var files = Files.list(Path.of("src/main/resources/translations"))) {
            assertEquals(List.of("Locale_KO.yml"), files.map(p -> p.getFileName().toString()).toList());
        }
    }
    @Test public void koreanCommandsAreDeclared() throws Exception {
        Map<?, ?> commands = (Map<?, ?>) resource("plugin.yml").get("commands");
        assertEquals(Set.of("상점", "상점관리", "상점수익"), commands.keySet());
        assertEquals("kokonut_chestshop", resource("plugin.yml").get("name"));
        assertEquals("Locale_KO", resource("config.yml").get("language"));
    }
}
