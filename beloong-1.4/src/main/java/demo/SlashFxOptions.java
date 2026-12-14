package demo;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** 刀光粒子参数：用哪套贴图 + 绕镜头平面转多少度。 */
public record SlashFxOptions(String tex,float roll) implements ParticleOptions {
    public static final MapCodec<SlashFxOptions> MAP_CODEC=RecordCodecBuilder.mapCodec(i->i.group(
        Codec.STRING.fieldOf("tex").forGetter(SlashFxOptions::tex),
        Codec.FLOAT.fieldOf("roll").forGetter(SlashFxOptions::roll)
    ).apply(i,SlashFxOptions::new));

    public static final StreamCodec<RegistryFriendlyByteBuf,SlashFxOptions> STREAM_CODEC=StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8,SlashFxOptions::tex,
        ByteBufCodecs.FLOAT,SlashFxOptions::roll,
        SlashFxOptions::new);

    @Override public ParticleType<SlashFxOptions> getType(){return Assets.SLASH_FX.get();}
}
