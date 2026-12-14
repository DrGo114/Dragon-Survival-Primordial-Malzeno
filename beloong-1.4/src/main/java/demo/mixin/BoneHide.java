package demo.mixin;
import demo.FormIds;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import demo.BoneNames;
import demo.ClientOffsets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import software.bernie.geckolib.cache.object.GeoBone;
import java.util.*;

/**
 * 第一人称骨骼处理：
 *  - 龙形态：藏头颈（维持原来的效果）
 *  - 龙娘：隐藏头部网格，并按配置位移模型
 * 位移只作用于自己的模型，别人看到的永远不偏移，保证模型与判定框重合。
 */
@Mixin(value=by.dragonsurvivalteam.dragonsurvival.client.render.entity.dragon.DragonRenderer.class,remap=false)
public class BoneHide {
    private static final String SIG="renderRecursively(Lcom/mojang/blaze3d/vertex/PoseStack;Lby/dragonsurvivalteam/dragonsurvival/common/entity/DragonEntity;Lsoftware/bernie/geckolib/cache/object/GeoBone;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZFIII)V";

    /** 真正的骨架根节点；别的“根”只是没有父级的装饰骨骼。 */
    private static final java.util.Set<String> PRIMARY_ROOTS=java.util.Set.of("Root","torso");

    @Shadow private boolean calculatingBonesOnly;

    private static final Map<GeoBone,boolean[]> SAVED=Collections.synchronizedMap(new IdentityHashMap<>());

    private static boolean isSelf(by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity entity){
        Player p=entity.getPlayer();
        if(p==null)return false;
        Minecraft mc=Minecraft.getInstance();
        if(p!=mc.player)return false;
        var h=by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider.getData(p);
        return h!=null&&h.isDragon()&&FormIds.owns(h.speciesId());
    }

    private static boolean maiden(by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity entity){
        var h=by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider.getData(entity.getPlayer());
        return FormIds.MAIDEN.equals(h.speciesId().toString());
    }

    private static double[] offset(by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity entity){
        if(!isSelf(entity))return null;
        if(!maiden(entity))return null;                 // 龙形态不动
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null)return null;
        if(mc.screen!=null)return ClientOffsets.inventory();
        if(mc.options.getCameraType().isFirstPerson())return ClientOffsets.firstPerson();
        // 第三人称的位移只给龙形态用；龙娘保持原位，否则会埋进地里
        if(maiden(entity))return null;
        double[] base=ClientOffsets.thirdPerson();
        double g=0;try{g=by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider.getData(entity.getPlayer()).getGrowth();}catch(Throwable t){}
        if(g>=ClientOffsets.grownThreshold())return new double[]{base[0],ClientOffsets.grownY(),base[2]};
        return base;
    }

    @Inject(method=SIG,at=@At("HEAD"),remap=false)
    private void mzHide(PoseStack pose,by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity entity,GeoBone bone,
                        RenderType type,MultiBufferSource buffers,VertexConsumer consumer,boolean reRender,
                        float tick,int pack,int color,int order,CallbackInfo ci){
        if(calculatingBonesOnly||bone==null)return;
        if(PRIMARY_ROOTS.contains(bone.getName())){
            double[] off=offset(entity);
            if(off!=null&&(off[0]!=0||off[1]!=0||off[2]!=0))pose.translate(off[0],off[1],off[2]);
        }
        if(!isSelf(entity))return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||mc.screen!=null||!mc.options.getCameraType().isFirstPerson())return;
        String name=bone.getName();
        if(maiden(entity)){
            if(mc.getCameraEntity()!=entity.getPlayer())return;
            GeoBone parent=bone;
            while(parent!=null&&!BoneNames.MAIDEN_HEAD.contains(parent.getName()))parent=parent.getParent();
            if(parent==null)return;
            SAVED.put(bone,new boolean[]{bone.isHidden(),bone.isHidingChildren()});
            // Keep traversal for camera and shoulder locators; suppress geometry only.
            bone.setHidden(true);
            bone.setChildrenHidden(false);
        }else{
            if(!BoneNames.HIDE_PRIMORDIAL.contains(name))return;
            SAVED.put(bone,new boolean[]{bone.isHidden(),bone.isHidingChildren()});
            bone.setHidden(true);
        }
    }

    @Inject(method=SIG,at=@At("RETURN"),remap=false)
    private void mzRestore(PoseStack pose,by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity entity,GeoBone bone,
                           RenderType type,MultiBufferSource buffers,VertexConsumer consumer,boolean reRender,
                           float tick,int pack,int color,int order,CallbackInfo ci){
        if(calculatingBonesOnly||bone==null)return;
        boolean[] v=SAVED.remove(bone);
        if(v==null)return;
        bone.setHidden(v[0]);
        bone.setChildrenHidden(v[1]);
    }
}
