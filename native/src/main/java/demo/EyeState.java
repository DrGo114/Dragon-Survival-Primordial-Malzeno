package demo;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="malzeno")
public final class EyeState {
    private static final Map<ServerPlayer,String> sent = new WeakHashMap<>();
    private static final Map<Player,String> received = new WeakHashMap<>();

    private static String form(ServerPlayer p) {
        return p.isAlive() && Malzeno.species(p).equals("malzeno:maiden")
            ? Malzeno.form(p) : "normal";
    }
    private static VisualSync packet(ServerPlayer p, String form) {
        return new VisualSync(p.getId(), "@eye/"+form, p.level().getGameTime(), 0);
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        String current = form(p);
        String previous = sent.getOrDefault(p,"normal");
        if (!current.equals(previous) || (!current.equals("normal") && p.tickCount % 40 == 0))
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, packet(p,current));
        if (current.equals("normal")) sent.remove(p); else sent.put(p,current);
    }
    @SubscribeEvent public static void track(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer p)
            PacketDistributor.sendToPlayer(viewer, packet(p,form(p)));
    }
    static void receive(Player viewer,int id,String form) {
        if (viewer.level().getEntity(id) instanceof Player p) received.put(p,form);
    }
    static String get(Player p) {
        String form = received.get(p);
        if (form != null) return form;
        return p.hasEffect(Assets.BLOOD) ? "blood_erosion" : p.hasEffect(Assets.AMALA) ? "amala" : "normal";
    }
}
