package demo;

import by.dragonsurvivalteam.dragonsurvival.client.render.ClientDragonRenderer;
import by.dragonsurvivalteam.dragonsurvival.network.emotes.SyncEmote;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.emotes.DragonEmote;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT)
public final class EmoteMusic {
    private static final String DANCE="emoji_RatDance", GUITAR="emoji_HeraldOfDarkness";
    // Vanilla 1.21.1 jukebox metadata. Length is used only when playback cannot start (e.g. muted).
    private record Disc(String id, String title, int seconds) {}
    private static final Disc[] DISCS={
        new Disc("pigstep","Pigstep",149), new Disc("creator","Creator",176),
        new Disc("creator_music_box","Creator (Music Box)",73), new Disc("precipice","Precipice",299),
        new Disc("otherside","otherside",195), new Disc("relic","Relic",218),
        new Disc("cat","Cat",185), new Disc("blocks","Blocks",345),
        new Disc("chirp","Chirp",185), new Disc("far","Far",174),
        new Disc("mall","Mall",197), new Disc("mellohi","Mellohi",96),
        new Disc("stal","Stal",150), new Disc("strad","Strad",188),
        new Disc("wait","Wait",238), new Disc("ward","Ward",251),
        new Disc("5","5",178), new Disc("11","11",71), new Disc("13","13",178)
    };

    public static boolean musical(String key) {
        return DANCE.equals(key) || GUITAR.equals(key);
    }

    private static int index(boolean guitar) {
        String id=guitar ? BranchKeys.guitarDisc : BranchKeys.danceDisc;
        for(int i=0;i<DISCS.length;i++) if(DISCS[i].id.equals(id)) return i;
        return guitar ? 1 : 0;
    }

    static Component label(boolean guitar) {
        return Component.translatable(guitar ? "malzeno.panel.guitar" : "malzeno.panel.dance",
                DISCS[index(guitar)].title);
    }

    static void cycle(boolean guitar, int step) {
        String id=DISCS[Math.floorMod(index(guitar)+step,DISCS.length)].id;
        if(guitar) BranchKeys.guitarDisc=id;
        else BranchKeys.danceDisc=id;
        BranchKeys.save();
    }

    private static EmoteMusic current;
    private final Player owner;
    private final DragonEmote emote;
    private final SoundInstance track;
    private int remaining;
    private boolean started;

    private EmoteMusic(Minecraft mc, DragonEmote emote) {
        this.owner=mc.player;
        this.emote=emote;
        Disc disc=DISCS[index(GUITAR.equals(emote.animationKey()))];
        remaining=disc.seconds*20;
        track=new SimpleSoundInstance(ResourceLocation.withDefaultNamespace("music_disc."+disc.id),
                SoundSource.RECORDS,1f,1f,RandomSource.create(),false,0,
                SoundInstance.Attenuation.NONE,0,0,0,true);
        mc.getSoundManager().play(track);
        started=mc.getSoundManager().isActive(track);
    }

    private static void clear(Minecraft mc) {
        if(current!=null) mc.getSoundManager().stop(current.track);
        current=null;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();
        var player=mc.player;
        if(player==null || mc.level==null || !player.isAlive() || !FormIds.owns(player)) {
            clear(mc);
            return;
        }
        if(mc.isPaused()) return;
        var dragon=ClientDragonRenderer.getDragon(player);
        DragonEmote playing=null;
        if(dragon!=null) for(var e:dragon.getCurrentlyPlayingEmotes()) {
            if(e!=null && musical(e.animationKey())) { playing=e; break; }
        }
        if(current!=null && (current.owner!=player || current.emote!=playing)) clear(mc);
        if(playing==null) return;
        if(current==null) {
            current=new EmoteMusic(mc,playing);
            return;
        }
        if(mc.getSoundManager().isActive(current.track)) {
            current.started=true;
            return;
        }
        if(!current.started && --current.remaining>0) return;
        clear(mc);
        dragon.stopEmote(playing);
        PacketDistributor.sendToServer(new SyncEmote(player.getId(),playing,true));
    }
}
