package demo;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLPaths;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

final class BranchKeys {
    private static final String[] names = {"heart_stab","hagun_slash","ruin_burst","ripper_lance"};
    private static final InputConstants.Key[] keys = new InputConstants.Key[names.length];
    private static final Path path = FMLPaths.CONFIGDIR.get().resolve("malzeno-input.properties");
    static boolean shieldFire;
    static String danceDisc="pigstep", guitarDisc="creator";

    static {
        if (Files.isRegularFile(path)) {
            Properties data = new Properties();
            try (var reader = Files.newBufferedReader(path)) {
                data.load(reader);
                danceDisc=data.getProperty("danceDisc",danceDisc);
                guitarDisc=data.getProperty("guitarDisc",guitarDisc);
                shieldFire = Boolean.parseBoolean(data.getProperty("shieldFire"));
                for (int i=0; i<keys.length; i++) {
                    String value = data.getProperty(names[i]);
                    if (value != null) keys[i] = InputConstants.getKey(value);
                }
            } catch (Exception e) {
                com.mojang.logging.LogUtils.getLogger().warn("Cannot load Malzeno controls", e);
            }
        }
    }

    static InputConstants.Key key(int i) {
        if (keys[i] != null) return keys[i];
        var options = Minecraft.getInstance().options;
        return (i%2==0 ? options.keyAttack : options.keyUse).getKey();
    }

    static Component label(int i) {
        return Component.translatable("malzeno.panel."+names[i], key(i).getDisplayName());
    }

    static void bind(int i, InputConstants.Key next) {
        if (key(i^1).equals(next)) keys[i^1] = key(i);
        keys[i] = next;
        save();
    }

    static void reset() {
        java.util.Arrays.fill(keys, null);
        save();
    }

    static void save() {
        Properties data = new Properties();
        data.setProperty("danceDisc",danceDisc);
        data.setProperty("guitarDisc",guitarDisc);
        data.setProperty("shieldFire", Boolean.toString(shieldFire));
        for (int i=0; i<keys.length; i++)
            if (keys[i]!=null) data.setProperty(names[i], keys[i].getName());
        try (var writer = Files.newBufferedWriter(path)) {
            data.store(writer, "Malzeno client controls");
        } catch (java.io.IOException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Cannot save Malzeno controls", e);
        }
    }
}
