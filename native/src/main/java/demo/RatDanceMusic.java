package demo;

import by.dragonsurvivalteam.dragonsurvival.client.render.ClientDragonRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** 龙形态 RatDance：表情开始放曲子，表情被打断就掐。 */
@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class RatDanceMusic {
    private static final String KEY="dragdance";
    private static final String EMOTE="emoji_RatDance";
    private static Track track;

    static final class Track extends AbstractTickableSoundInstance {
        Track(SoundEvent ev,Player p){
            super(ev,SoundSource.PLAYERS,RandomSource.create());
            this.looping=false;
            this.delay=0;
            this.volume=1f;
            this.pitch=1f;
            this.relative=false;
            this.attenuation=Attenuation.LINEAR;
            this.x=p.getX(); this.y=p.getY(); this.z=p.getZ();
        }
        @Override public void tick(){
            var p=Minecraft.getInstance().player;
            if(p==null||Minecraft.getInstance().level==null){stop();return;}
            this.x=p.getX(); this.y=p.getY(); this.z=p.getZ();
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null)return;
        var dragon=ClientDragonRenderer.getDragon(mc.player);
        boolean playing=false;
        if(dragon!=null){
            for(var e:dragon.getCurrentlyPlayingEmotes()){
                if(e!=null&&EMOTE.equals(e.animationKey())){playing=true;break;}
            }
        }
        if(playing){
            if(track==null||track.isStopped()){
                var holder=Assets.SOUND_MAP.get(KEY);
                if(holder==null)return;
                track=new Track(holder.get(),mc.player);
                mc.getSoundManager().play(track);
            }
        }else if(track!=null){
            mc.getSoundManager().stop(track);
            track=null;
        }
    }
}
