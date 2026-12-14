package demo;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** 变身特效参数：跟着谁 + 哪一套序列（月华 / 蝠群）。 */
public record ConvergenceFx(int owner,String kind) implements ParticleOptions {
    public static final MapCodec<ConvergenceFx> MAP_CODEC=RecordCodecBuilder.mapCodec(i->i.group(
        Codec.INT.fieldOf("owner").forGetter(ConvergenceFx::owner),
        Codec.STRING.fieldOf("kind").forGetter(ConvergenceFx::kind)
    ).apply(i,ConvergenceFx::new));

    public static final StreamCodec<RegistryFriendlyByteBuf,ConvergenceFx> STREAM_CODEC=StreamCodec.composite(
        ByteBufCodecs.INT,ConvergenceFx::owner,
        ByteBufCodecs.STRING_UTF8,ConvergenceFx::kind,
        ConvergenceFx::new);

    @Override public ParticleType<ConvergenceFx> getType(){return Assets.CONVERGENCE_FX.get();}
}
