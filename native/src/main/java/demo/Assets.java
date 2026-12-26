package demo;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import java.util.*;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;

public final class Assets {
    static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE,"malzeno");
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT,"malzeno");
    static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> ENTITIES =
        DeferredRegister.create(Registries.ENTITY_TYPE,"malzeno");
    static final DeferredHolder<net.minecraft.world.entity.EntityType<?>,net.minecraft.world.entity.EntityType<WyrmDecoy>> DECOY =
        ENTITIES.register("wyrm_decoy",()->net.minecraft.world.entity.EntityType.Builder.<WyrmDecoy>of(WyrmDecoy::new,net.minecraft.world.entity.MobCategory.MISC)
            .sized(1.6f,2.2f).noSave().noSummon().clientTrackingRange(8).build("malzeno:wyrm_decoy"));
    static void attributes(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event){
        event.put(DECOY.get(),net.minecraft.world.entity.Mob.createMobAttributes().build());
    }
    /** 剑气实体。 */
    private static final DeferredHolder<net.minecraft.world.entity.EntityType<?>,net.minecraft.world.entity.EntityType<?>> WAVE =
        ENTITIES.register("wave",()->net.minecraft.world.entity.EntityType.Builder.<MalzenoWave>of(MalzenoWave::new,net.minecraft.world.entity.MobCategory.MISC)
            .sized(2.0f,2.0f).clientTrackingRange(8).updateInterval(1).build("malzeno:wave"));
    /** 超杀立体特效载体。 */
    private static final DeferredHolder<net.minecraft.world.entity.EntityType<?>,net.minecraft.world.entity.EntityType<?>> VFX =
        ENTITIES.register("cb_vfx",()->net.minecraft.world.entity.EntityType.Builder.<CbVfx>of(CbVfx::new,net.minecraft.world.entity.MobCategory.MISC)
            .sized(1.0f,1.0f).clientTrackingRange(16).updateInterval(1).build("malzeno:cb_vfx"));
    @SuppressWarnings("unchecked")
    static net.minecraft.world.entity.EntityType<CbVfx> vfx(){return (net.minecraft.world.entity.EntityType<CbVfx>)VFX.get();}
    @SuppressWarnings("unchecked")
    static net.minecraft.world.entity.EntityType<MalzenoWave> wave(){return (net.minecraft.world.entity.EntityType<MalzenoWave>)WAVE.get();}
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("malzeno");
    static final net.neoforged.neoforge.registries.DeferredBlock<HoneyFloor> HONEY_FLOOR =
        BLOCKS.register("honey_floor", HoneyFloor::new);
    static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT,"malzeno");
    static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>,net.minecraft.core.particles.ParticleType<ConvergenceFx>> CONVERGENCE_FX =
        PARTICLES.register("convergence_fx",()->new net.minecraft.core.particles.ParticleType<ConvergenceFx>(false){
            @Override public com.mojang.serialization.MapCodec<ConvergenceFx> codec(){return ConvergenceFx.MAP_CODEC;}
            @Override public net.minecraft.network.codec.StreamCodec<? super net.minecraft.network.RegistryFriendlyByteBuf,ConvergenceFx> streamCodec(){return ConvergenceFx.STREAM_CODEC;}
        });
    @SuppressWarnings("unchecked")
    static net.minecraft.core.particles.ParticleType<ConvergenceFx> convergence(){return (net.minecraft.core.particles.ParticleType<ConvergenceFx>)CONVERGENCE_FX.get();}
    static final Map<String, DeferredHolder<net.minecraft.core.particles.ParticleType<?>,SimpleParticleType>> sprites = new LinkedHashMap<>();
    /** 音效表：客户端要按名字取 SoundEvent（用来自己控制长音效的起停）。 */
    static final Map<String, DeferredHolder<SoundEvent,SoundEvent>> SOUND_MAP = new LinkedHashMap<>();
    /** 刀光贴图的固定顺序；slash_fx 粒子按这个顺序 × 8 帧取精灵。 */
    static final java.util.List<String> SLASH_TEX_ORDER = java.util.List.of(
        "mz_slash_normal","mz_slash_blooderosion","mz_slash_amala",
        "mz_thrust_normal","mz_thrust_blooderosion","mz_thrust_amala");
    /** 带旋转角与贴图名的刀光粒子类型（X 形交叉靠它一次传两个角度）。 */
    static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>,net.minecraft.core.particles.ParticleType<SlashFxOptions>> SLASH_FX =
        PARTICLES.register("slash_fx",()->new net.minecraft.core.particles.ParticleType<SlashFxOptions>(false){
            @Override public com.mojang.serialization.MapCodec<SlashFxOptions> codec(){return SlashFxOptions.MAP_CODEC;}
            @Override public net.minecraft.network.codec.StreamCodec<? super net.minecraft.network.RegistryFriendlyByteBuf,SlashFxOptions> streamCodec(){return SlashFxOptions.STREAM_CODEC;}
        });
    public static final DeferredHolder<MobEffect,MobEffect> BLOOD = status("blood_erosion",0x8F202B);
    public static final DeferredHolder<MobEffect,MobEffect> AMALA = status("amala",0xA9DFE2);
    static final DeferredHolder<MobEffect,MobEffect> BLOOD_AWAKENING = status("blood_awakening",0xB52C44);
    static final DeferredHolder<MobEffect,MobEffect> ARC_BLADE = status("arcblade_cycle",0x91C5F0);
    public static final DeferredHolder<MobEffect,MobEffect> ARMOR_BREAK=EFFECTS.register("armor_break",()->new MobEffect(MobEffectCategory.HARMFUL,0x8a4b2a){});
    /** 残日印记（龙娘残日斩命中）。 */
    public static final DeferredHolder<MobEffect,MobEffect> SUN_MARK=EFFECTS.register("sun_mark",()->new MobEffect(MobEffectCategory.HARMFUL,0xFF8A3D){});
    /** 皎月印记（龙娘月光奏鸣命中）。 */
    public static final DeferredHolder<MobEffect,MobEffect> MOON_MARK=EFFECTS.register("moon_mark",()->new MobEffect(MobEffectCategory.HARMFUL,0x7FD4F0){});
    public static final DeferredHolder<MobEffect,MobEffect> DIZZY =
        EFFECTS.register("dizzy",()->new MobEffect(MobEffectCategory.HARMFUL,0xFFB62B){});
    public static final DeferredHolder<MobEffect,MobEffect> LACERATION=EFFECTS.register("laceration",()->new MobEffect(MobEffectCategory.HARMFUL,0xB03A3A){});
    public static final DeferredHolder<MobEffect,MobEffect> FEAR=EFFECTS.register("fear",()->new MobEffect(MobEffectCategory.HARMFUL,0x6A4C93){});
    static final DeferredHolder<MobEffect,MobEffect> TETANUS=EFFECTS.register("tetanus",()->new MobEffect(MobEffectCategory.HARMFUL,0x8a653d){}
        .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH,ResourceLocation.parse("malzeno:tetanus"),-.1,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    private static DeferredHolder<MobEffect,MobEffect> status(String name,int color){
        return EFFECTS.register(name,()->new MobEffect(MobEffectCategory.BENEFICIAL,color){});
    }
    static void register(IEventBus bus){
        for(String name:List.of("landing_girl","landing_dragon","amala_convergence","blood_bat_swarm","moon_sword","sunset_slash","eclipse_hooks","blood_sonic_boom","mz_slash_normal","mz_slash_blooderosion","mz_slash_amala","mz_thrust_normal","mz_thrust_blooderosion","mz_thrust_amala"))
            sprites.put(name,PARTICLES.register(name,()->new SimpleParticleType(false){}));
        try(var reader=new InputStreamReader(Assets.class.getResourceAsStream("/assets/malzeno/sounds.json"), java.nio.charset.StandardCharsets.UTF_8)){
            for(String key:JsonParser.parseReader(reader).getAsJsonObject().keySet())
                SOUND_MAP.put(key,SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("malzeno",key))));
        }catch(java.io.IOException ex){throw new java.io.UncheckedIOException(ex);}
        PARTICLES.register(bus); SOUNDS.register(bus); BLOCKS.register(bus); EFFECTS.register(bus); ENTITIES.register(bus);
    }
    static void particle(ServerPlayer p,String name,Vec3 pos,Vec3 velocity){
        p.serverLevel().sendParticles(sprites.get(name).get(),pos.x,pos.y,pos.z,0,velocity.x,velocity.y,velocity.z,1);
    }
}
