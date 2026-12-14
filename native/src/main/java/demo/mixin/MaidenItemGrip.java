package demo.mixin;

import by.dragonsurvivalteam.dragonsurvival.client.render.entity.dragon.DragonItemRenderLayer;
import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import software.bernie.geckolib.cache.object.GeoBone;

/** 龙娘：手心落点保留，只在绘制真实手持物时换成原版人形第三人称朝向，并补上左手镜像。 */
@Mixin(value=DragonItemRenderLayer.class, remap=false)
abstract class MaidenItemGrip {
    private static final String BONE_SIG="renderStackForBone(Lcom/mojang/blaze3d/vertex/PoseStack;Lsoftware/bernie/geckolib/cache/object/GeoBone;Lnet/minecraft/world/item/ItemStack;Lby/dragonsurvivalteam/dragonsurvival/common/entity/DragonEntity;Lnet/minecraft/client/renderer/MultiBufferSource;FII)V";
    private static final String RENDER_SIG="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lby/dragonsurvivalteam/dragonsurvival/common/entity/DragonEntity;Lsoftware/bernie/geckolib/cache/object/BakedGeoModel;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;FII)V";

    private static boolean isMaiden(net.minecraft.world.entity.player.Player p) {
        try {
            return by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider.getData(p)
                    .speciesId().getPath().equals("maiden");
        } catch (Throwable t) { return false; }
    }

    @ModifyArgs(method=BONE_SIG, at=@At(value="INVOKE", target="Lcom/mojang/blaze3d/vertex/PoseStack;rotateAround(Lorg/joml/Quaternionf;FFF)V"))
    private void mzGrip(Args args, PoseStack stack, GeoBone bone, ItemStack item, DragonEntity dragon,
                        MultiBufferSource buffers, float partial, int light, int overlay) {
        var p=dragon.getPlayer();
        if(p==null||!isMaiden(p)) return;
        String n=bone.getName();
        if(!"RightItem".equals(n)&&!"LeftItem".equals(n)) return;
        Quaternionf inverseItem=new Quaternionf()
                .rotationZYX(bone.getRotZ(),bone.getRotY(),bone.getRotX()).invert();
        Quaternionf grip=new Quaternionf(inverseItem).mul(inverseItem)
                .rotateZ((float)Math.PI)
                .rotateX((float)(-Math.PI/2))
                .rotateY((float)Math.PI);
        args.set(0,grip);
    }

    @ModifyArgs(method=RENDER_SIG, at=@At(value="INVOKE", target="Lnet/minecraft/client/renderer/entity/ItemRenderer;renderStatic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;III)V"))
    private void mzMirrorOffhand(Args args) {
        if(!(args.get(0) instanceof net.minecraft.world.entity.player.Player player)) return;
        if(!isMaiden(player)) return;
        if(args.get(2)==ItemDisplayContext.THIRD_PERSON_LEFT_HAND) args.set(3,true);
    }
}
