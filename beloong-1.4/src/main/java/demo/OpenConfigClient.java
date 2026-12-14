package demo;

import net.minecraft.client.Minecraft;

final class OpenConfigClient {
    private OpenConfigClient() {}
    static void open(OpenConfig config) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) mc.setScreen(new MalzenoConfigScreen(config.balance(), config.reverse(), config.impactFlash()));
    }
}
