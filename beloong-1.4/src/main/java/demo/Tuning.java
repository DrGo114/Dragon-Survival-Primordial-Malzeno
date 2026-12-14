package demo;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

final class Tuning {
    static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("malzeno", "combat/skills.json");

    static void add(AddReloadListenerEvent event) {
        event.addListener((ResourceManagerReloadListener) resources -> {
            try (Reader reader = resources.openAsReader(FILE)) {
                var next = readSkills(JsonParser.parseReader(reader).getAsJsonObject());
                if (!next.keySet().containsAll(Malzeno.skills.keySet())) {
                    throw new IllegalArgumentException("Missing required skill");
                }
                Malzeno.skills = next;
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        });
    }

    static Map<String, JsonObject> readSkills(JsonObject config) {
        var curves = config.getAsJsonObject("dragon_damage").getAsJsonObject("curves");
        Map<String, JsonObject> skills = new HashMap<>();
        for (var row : config.getAsJsonArray("skills")) {
            var skill = row.getAsJsonObject();
            String id = skill.get("id").getAsString();
            if (id.equals("throw") && skill.has("charged_after_ticks")) {
                int ticks = skill.get("charged_after_ticks").getAsInt();
                if (ticks < 1 || ticks > 200) throw new IllegalArgumentException("charged_after_ticks must be 1..200");
            }
            if (skills.put(id, skill) != null) throw new IllegalArgumentException("Duplicate skill " + id);
            for (var form : skill.getAsJsonArray("forms")) {
                var variant = form.getAsJsonObject();
                String context = id + "/" + variant.get("id").getAsString();
                boolean usesReference = validateDamageReference(variant, curves, context);
                if (variant.has("counter")) validateDamageReference(variant.getAsJsonObject("counter"), curves, context + "/counter");
                if (!variant.has("windows")) continue;
                for (var frame : variant.getAsJsonArray("windows")) {
                    var window = frame.getAsJsonObject();
                    int start = window.get("start_tick").getAsInt();
                    int end = window.get("end_tick").getAsInt();
                    boolean windowReference = validateDamageReference(window, curves, context);
                    if (start < 0 || end < start
                        || (window.has("damage") && !validAmount(window, "damage"))
                        || (window.has("damage_share") && !validAmount(window, "damage_share"))
                        || (window.has("charged_damage_share") && !validAmount(window, "charged_damage_share"))
                        || (!window.has("damage") && !window.has("damage_share") && !usesReference && !windowReference)) {
                        throw new IllegalArgumentException("Invalid attack window in " + context + " at tick " + start);
                    }
                }
            }
        }
        return Map.copyOf(skills);
    }

    private static boolean validateDamageReference(JsonObject move, JsonObject curves, String context) {
        if (!move.has("damage_reference")) return false;
        var reference = move.getAsJsonObject("damage_reference");
        if (!reference.has("curve") || !curves.has(reference.get("curve").getAsString())
            || !validAmount(reference, "charge_multiplier")) {
            throw new IllegalArgumentException("Invalid damage_reference in " + context);
        }
        return true;
    }

    private static boolean validAmount(JsonObject object, String key) {
        var value = object.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return false;
        float amount = value.getAsFloat();
        return Float.isFinite(amount) && amount >= 0;
    }
}
