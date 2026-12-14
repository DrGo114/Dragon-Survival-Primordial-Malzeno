package demo;

import com.mojang.logging.LogUtils;
import java.io.*;
import java.nio.file.*;
import java.util.HashSet;
import net.neoforged.fml.loading.FMLPaths;

/** Process-local only. Never accepts a remote request to enable logging. */
public final class Diag {
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();
    private static final HashSet<String> seen = new HashSet<>();
    private static volatile boolean enabled;
    private static BufferedWriter out;
    private static long remaining;

    public static boolean enabled() { return enabled; }

    public static synchronized void setEnabled(boolean value) {
        if (enabled == value) return;
        seen.clear();
        if (!value) {
            enabled = false;
            try { out.close(); } catch (IOException ex) { LOGGER.warn("Closing Malzeno log", ex); }
            out = null;
            return;
        }
        try {
            Path path = FMLPaths.GAMEDIR.get().resolve("logs/malzeno-diag.log");
            Files.createDirectories(path.getParent());
            if (Files.exists(path) && Files.size(path) >= 4000000L)
                Files.move(path,path.resolveSibling("malzeno-diag.previous.log"),StandardCopyOption.REPLACE_EXISTING);
            out = Files.newBufferedWriter(path, StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            remaining = 4194304L - Files.size(path);
            enabled = true;
            log("Session " + java.time.LocalDate.now() + " " + net.neoforged.fml.ModList.get().getMods().stream()
                .filter(m -> java.util.Set.of("malzeno","dragonsurvival","geckolib","neoforge","minecraft").contains(m.getModId()))
                .map(m -> m.getModId()+"="+m.getVersion()).toList());
        } catch (IOException ex) { LOGGER.warn("Opening Malzeno log",ex); }
    }

    public static synchronized void once(String key, String s) {
        if (!enabled) return;
        if (seen.size() >= 2048) seen.clear();
        if (seen.add(key)) log(s);
    }

    public static synchronized void log(String s) {
        if (!enabled) return;
        try {
            String line = "["+java.time.LocalTime.now()+"] "+s+System.lineSeparator();
            out.write(line);
            out.flush();
            remaining -= line.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            if (remaining <= 0) setEnabled(false);
        } catch (IOException ex) {
            setEnabled(false);
            LOGGER.warn("Malzeno diagnostic logging stopped",ex);
        }
    }

    public static void warn(String s) { LOGGER.warn(s); log(s); }
}

