package demo;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "malzeno", value = Dist.CLIENT)
public final class LocalizedTooltips {
    private record ColorSpan(int start, String text, int rgb) {}

    private static final Map<String, List<ColorSpan>> COLORS = loadColors("zh_cn");
    private static final Map<String, List<ColorSpan>> EN_COLORS = loadColors("en_us");

    private LocalizedTooltips() {}

    private static Map<String, List<ColorSpan>> loadColors(String locale) {
        var spansByKey = new HashMap<String, List<ColorSpan>>();
        try (var input = LocalizedTooltips.class.getResourceAsStream("/assets/malzeno/text/" + locale + "_colors.json")) {
            if (input == null) return Map.of();
            var data = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
            data.entrySet().forEach(entry -> {
                var spans = entry.getValue().getAsJsonArray().asList().stream().map(value -> {
                    var span = value.getAsJsonObject();
                    return new ColorSpan(span.get("start").getAsInt(), span.get("text").getAsString(),
                        Integer.parseInt(span.get("color").getAsString(), 16));
                }).toList();
                spansByKey.put(entry.getKey(), spans);
            });
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return Map.copyOf(spansByKey);
    }

    public static MutableComponent component(String key, Object... args) {
        var spans = ("zh_cn".equals(Minecraft.getInstance().getLanguageManager().getSelected()) ? COLORS : EN_COLORS).get(key);
        if (spans == null)
            return Component.translatable(key, args);

        String text = Language.getInstance().getOrDefault(key);
        var result = Component.empty();
        int end = 0;
        for (var span : spans) {
            // Resource packs can replace the translation independently of its original styling.
            if (span.start() < end || !text.startsWith(span.text(), span.start()))
                return Component.translatable(key, args);
            result.append(text.substring(end, span.start()));
            result.append(Component.literal(span.text()).withColor(span.rgb()));
            end = span.start() + span.text().length();
        }
        return result.append(text.substring(end));
    }

    @SubscribeEvent
    public static void addItemLore(ItemTooltipEvent event) {
        String item = event.getItemStack().getDescriptionId();
        if (!item.startsWith("item.malzeno.")) return;
        String key = switch (item) {
            case "item.malzeno.moon_hook", "item.malzeno.sun_hook" -> "item.malzeno.mirror_hooks.lore";
            default -> item + ".lore";
        };
        if (!I18n.exists(key)) key = item + ".tooltip";
        if (!I18n.exists(key)) return;

        var minecraft = Minecraft.getInstance();
        if (minecraft.font == null) return;
        int width = Math.min(260, Math.max(90, minecraft.getWindow().getGuiScaledWidth() - 40));
        var lore = component(key).withStyle(ChatFormatting.GRAY);
        for (var line : minecraft.font.getSplitter().splitLines(lore, width, Style.EMPTY)) {
            var lineComponent = Component.empty();
            line.visit((style, text) -> {
                lineComponent.append(Component.literal(text).setStyle(style));
                return Optional.empty();
            }, Style.EMPTY);
            event.getToolTip().add(lineComponent);
        }
    }
}
