package demo;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** One server-owned timing opportunity per cast. Never consult a client success flag. */
final class Zanshin {
    static final String ID = "form_and_flow";
    static final Set<String> BRANCHES = Set.of("heart_stab","hagun_slash","ruin_burst","ripper_lance");
    private static final Map<String,Integer> CLIPS = new HashMap<>();
    static {
        try (var in = Zanshin.class.getResourceAsStream("/malzeno-clip-ticks.json")) {
            if (in != null) JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8))
                .getAsJsonObject().entrySet().forEach(e -> CLIPS.put(e.getKey(), e.getValue().getAsInt()));
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    float damage = 1;
    private long opens = -1;
    private boolean sent;
    private int networkTicks;
    private int fraction;
    private String precharge = "";
    private int preTick;

    static boolean learned(ServerPlayer p) { return Options.level(p,ID)>0; }

    static int duration(int ticks, float multiplier) {
        return FlowTiming.duration(ticks,multiplier);
    }

    int frames() {
        return FlowTiming.frames(fraction++,damage);
    }

    private static void notify(ServerPlayer p,String event,long tick) {
        PacketDistributor.sendToPlayer(p,new VisualSync(p.getId(),"@flow/"+event,tick,Malzeno.bal(p)));
    }

    float consume(ServerPlayer p) {
        int rank=Options.level(p,ID);
        long now=p.level().getGameTime();
        long age=now-opens-networkTicks;
        float result=opens>=0?FlowTiming.bonus(rank,age):1f;
        boolean success=result>1;
        if (opens>=0 && Diag.enabled()) Diag.log("[Zanshin] release tick="+age+" rank="+rank+" damage="+result);
        if (success || sent) notify(p,success?"flash":"clear",now);
        opens=-1;
        sent=false;
        fraction=0;
        return result;
    }

    void start(ServerPlayer p) {
        damage=consume(p);
        precharge="";
    }

    void schedule(ServerPlayer p,int delay) {
        if (!learned(p)) return;
        // Shift the four-tick window by a bounded RTT without widening it.
        networkTicks=Math.clamp((p.connection.latency()+25)/50,0,4);
        opens=p.level().getGameTime()+delay;
        sent=false;
        if (delay==0) tick(p);
    }

    void tick(ServerPlayer p) {
        long now=p.level().getGameTime();
        if (opens>=0 && now>=opens) {
            if (now-opens>=FlowTiming.TOTAL+networkTicks || !learned(p)) { opens=-1; sent=false; }
            else if (!sent) { notify(p,"ring",opens); sent=true; }
        }
        if (!precharge.isEmpty() && !Malzeno.casting(p).equals("malzeno:"+precharge)) precharge="";
    }

    void precharge(ServerPlayer p,String key) {
        if (learned(p) && (key.equals("throw") || key.equals("moonlight_sonata") || key.equals("sunset_slash"))
                && !key.equals(precharge)) {
            precharge=key;
            preTick=p.tickCount;
        }
    }

    int holdStart(ServerPlayer p,String key) {
        int start=key.equals(precharge) && learned(p) ? preTick : p.tickCount;
        precharge="";
        return start;
    }

    boolean windingDown(ServerPlayer p){
        return opens>p.level().getGameTime() && learned(p);
    }

    String animation(ServerPlayer p,String name) {
        Integer ticks=CLIPS.get(name);
        if (ticks==null || name.startsWith("SP_Skill_") || name.startsWith("skill0_") || name.startsWith("Skill0_")) return name;
        if (!name.equals("Skill3_Wyrmspin") && !name.equals("Skill6_Henshin_To_GirlState") && !name.equals("Skill1_BackToDragon")
                && !name.equals("Skill3_FlashStrike_move")) schedule(p,duration(ticks,damage));
        return damage>1 ? name+"_flow" : name;
    }
}
