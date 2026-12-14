package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.codecs.ability.animation.AnimationLayer;
import by.dragonsurvivalteam.dragonsurvival.common.codecs.ability.animation.SimpleAbilityAnimation;
import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import com.mojang.datafixers.util.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Skill1 等局部技能连放时，GeckoLib 的呼吸控制器会以为自己还停在上一段动画里，
 * 导致第二次同名动画被拒收（投掷能“刷新”就是因为换了动画名）。
 * 这里在每次新的 BREATH 技能到达前，把那个控制器强制复位一次。
 */
@Mixin(DragonEntity.class)
public class BreathReset {
    private static final Map<Object,Object> BREATH = Collections.synchronizedMap(new WeakHashMap<>());
    /** 上一次发到 BREATH 层的动画名，用来判断「同名连放」。 */
    private static final Map<Object,String> LAST = Collections.synchronizedMap(new WeakHashMap<>());

    private static Object field(Object o,String name){
        for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass()){
            try{ Field f=c.getDeclaredField(name); f.setAccessible(true); return f.get(o); }
            catch(Throwable ignore){}
        }
        return null;
    }

    /** 注册控制器时把 name=="breath" 的那个抓住。 */
    @Inject(method="registerControllers",at=@At("TAIL"),require=0)
    private void mz$capture(software.bernie.geckolib.animation.AnimatableManager.ControllerRegistrar registrar,CallbackInfo ci){
        try{
            Object list=field(registrar,"controllers");
            if(!(list instanceof List<?> l))return;
            for(Object c:l){
                if("breath".equals(field(c,"name"))){ BREATH.put(this,c); return; }
            }
        }catch(Throwable t){ demo.AnimDebug.log("[RESET] capture err "+t); }
    }

    /** 新技能到来前复位，避免同名动画被当成“还在播”。 */
    @Inject(method="setCurrentAbilityAnimation",at=@At("HEAD"),require=0)
    private void mz$reset(Pair<?,?> pair,CallbackInfo ci){
        try{
            if(pair==null)return;
            Object anim=pair.getFirst();
            if(!(anim instanceof SimpleAbilityAnimation sa))return;
            if(sa.getLayer()!=AnimationLayer.BREATH)return;
            String name=String.valueOf(field(sa,"animationKey"));
            String prev=LAST.get(this);
            LAST.put(this,name);
            // 只在同名连放时复位：换动画名本来就会重启，不需要动
            if(!name.equals(prev))return;
            Object ctl=BREATH.get(this);
            if(ctl instanceof software.bernie.geckolib.animation.AnimationController<?> c){
                c.forceAnimationReset();
                demo.AnimDebug.log("[RESET] 同名连放，breath 已复位 -> "+name);
            }else{
                demo.AnimDebug.log("[RESET] 未拿到 breath 控制器");
            }
        }catch(Throwable t){ demo.AnimDebug.log("[RESET] err "+t); }
    }
}
