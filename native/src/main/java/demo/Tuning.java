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
                if (!variant.has("windows")) continue;
                for (var frame : variant.getAsJsonArray("windows")) {
                    var window = frame.getAsJsonObject();
                    int start = window.get("start_tick").getAsInt();
                    int end = window.get("end_tick").getAsInt();
                    var raw = window.get("damage");
                    if (start < 0 || end < start || raw == null || !raw.isJsonPrimitive()
                        || !raw.getAsJsonPrimitive().isNumber() || !Float.isFinite(raw.getAsFloat()) || raw.getAsFloat() < 0) {
                        throw new IllegalArgumentException("Invalid attack window in " + id + " at tick " + start);
                    }
                }
            }
        }
        return Map.copyOf(skills);
    }
}
