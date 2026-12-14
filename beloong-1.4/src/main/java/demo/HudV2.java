package demo;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.client.gui.hud.MagicHUD;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** 按 sample 排布：横向双向槽 + 中央纹章 + 上方六枚鳞片 + 下方状态/龙脉/就绪条。 */
@EventBusSubscriber(modid="malzeno",value=Dist.CLIENT)
public final class HudV2 {
    static boolean enabled=true;
    private static final float K=0.16f;
    private static final ResourceLocation PRIMORDIAL=ResourceLocation.parse(FormIds.PRIMORDIAL);
    private static final ResourceLocation MAIDEN=ResourceLocation.parse(FormIds.MAIDEN);
    private static final int SKILL_BAR_WIDTH=80;
    private static final int SKILL_BAR_RIGHT_MARGIN=20;
    private static final int SKILL_BAR_BOTTOM_INSET=20;
    private static final int READY_BANNER_WIDTH=110;
    private static final String DIR="textures/gui/hud2/";
    private static ResourceLocation tex(String n){return ResourceLocation.fromNamespaceAndPath("malzeno",DIR+n+".png");}
    private static final ResourceLocation BASE=tex("hud_balance_base");
    private static final ResourceLocation BASE_PURE=tex("hud_balance_base_pure");
    private static final ResourceLocation BASE_BLOOD=tex("hud_balance_base_blood");
    private static final ResourceLocation FILL=tex("hud_balance_fill");
    private static final ResourceLocation TICKS=tex("hud_balance_ticks");
    private static final ResourceLocation SCALE_EMPTY=tex("hud_scale_empty");
    private static final ResourceLocation SCALE_PURE=tex("hud_scale_pure");
    private static final ResourceLocation SCALE_BLOOD=tex("hud_scale_blood");
    private static final ResourceLocation MEDALLION=tex("hud_medallion");
    private static final ResourceLocation RIM=tex("hud_medallion_rim");
    private static final ResourceLocation GLOW=tex("hud_ready_glow");
    private static final ResourceLocation ICON_DRAGON=ResourceLocation.parse("malzeno:textures/gui/portraits/primordial_face.png");
    private static final ResourceLocation ICON_HUMAN=ResourceLocation.parse("malzeno:textures/gui/portraits/maiden_face.png");

    /** 相对纹章中心（design_pixels，y 向下） */
    private static final int[][] SLOTS={{-90,-39,42},{-54,-57,27},{-18,-66,9},{18,-66,-9},{54,-57,-27},{90,-39,-42}};

    private static ResourceLocation activeSpecies(){
        var player=Minecraft.getInstance().player;
        if(player==null||player.isSpectator())return null;
        var state=DragonStateProvider.getData(player);
        if(!state.isDragon())return null;
        var species=state.speciesId();
        return PRIMORDIAL.equals(species)||MAIDEN.equals(species)?species:null;
    }

    public static boolean replacesManaBar(){
        return activeSpecies()!=null;
    }

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        VeinClient.reset();
    }
    private static int px(float design){return Math.round(design*K);}

    @SubscribeEvent static void render(RenderGuiEvent.Post e){
        if(!enabled)return;
        var mc=Minecraft.getInstance();
        if(mc.options.hideGui)return;
        var species=activeSpecies();
        if(species==null)return;
        boolean empowered=VeinClient.empowered;
        String form=VeinClient.form;
        GuiGraphics g=e.getGuiGraphics();
        int w=g.guiWidth(),h=g.guiHeight();
        // Match the center of Dragon Survival's four ability slots, including user offsets.
        int med=px(100);
        int margin=Math.min(READY_BANNER_WIDTH/2+2,w/2);
        int cx=Math.clamp((long)w-SKILL_BAR_RIGHT_MARGIN-SKILL_BAR_WIDTH/2+MagicHUD.skillbarXOffset,
            margin,w-margin);
        int bottom=Math.max(0,h-med/2-2);
        long slotTop=(long)h-SKILL_BAR_BOTTOM_INSET+MagicHUD.skillbarYOffset;
        long row=slotTop-med/2-4;
        if(cx-px(512)/2<w/2+91)row=Math.min(row,h-50L);
        int cy=Math.clamp(row,Math.min(54,bottom),bottom);
        boolean blood="blood_erosion".equals(form);
        boolean pure="amala".equals(form);
        var pose=g.pose();
        boolean maiden=MAIDEN.equals(species);
        boolean ready=empowered&&VeinClient.vein>=6;

        // 双向槽（穿过纹章）
        int bw=px(512),bh=px(64);
        int bx=cx-bw/2,by=cy-bh/2;
        ResourceLocation base=blood?BASE_BLOOD:pure?BASE_PURE:BASE;
        g.blit(base,bx,by,bw,bh,0,0,512,64,512,64);
        int bal=Math.max(-100,Math.min(100,VeinClient.balance));
        if(bal!=0){
            float t=Math.abs(bal)/100f;
            int span=px(194);
            int filled=Math.max(1,Math.round(span*t));
            int fy=by+px(16),fh=px(32);
            int srcW=Math.max(1,Math.round(194*t));
            if(bal>0){
                g.blit(FILL,bx+px(304),fy,filled,fh,0,0,srcW,32,256,32);
            }else{
                g.blit(FILL,bx+px(208)-filled,fy,filled,fh,0,0,srcW,32,256,32);
            }
        }
        g.blit(TICKS,bx,by,bw,bh,0,0,512,64,512,64);

        // 六枚鳞片：纹章正上方呈弧形
        if(empowered){
            int sc=px(34);
            for(int i=0;i<6;i++){
                int[] s=SLOTS[i];
                pose.pushPose();
                pose.translate(cx+px(s[0]),cy+px(s[1]),0);
                pose.mulPose(Axis.ZP.rotationDegrees(s[2]));
                long since=System.currentTimeMillis()-VeinClient.fullAt;
                float grow=(VeinClient.vein>=6&&since<450)?1f+0.2f*(1f-since/450f):1f;
                int d=Math.round(sc*grow);
                g.blit(i<VeinClient.vein?(blood?SCALE_BLOOD:SCALE_PURE):SCALE_EMPTY,-d/2,-d/2,d,d,0,0,64,64,64,64);
                pose.popPose();
            }
        }

        // 纹章
        g.blit(MEDALLION,cx-med/2,cy-med/2,med,med,0,0,128,128,128,128);
        int ic=px(56);
        g.blit(maiden?ICON_HUMAN:ICON_DRAGON,cx-ic/2,cy-ic/2,ic,ic,0,0,128,128,128,128);
        if(ready)g.blit(GLOW,cx-med/2,cy-med/2,med,med,0,0,128,128,128,128);
        g.blit(RIM,cx-med/2,cy-med/2,med,med,0,0,128,128,128,128);

        // 文字：状态 → 龙脉（0 不显示）→ 就绪条
        var font=mc.font;
        String state=blood?net.minecraft.client.resources.language.I18n.get("effect.malzeno.blood_erosion"):pure?net.minecraft.client.resources.language.I18n.get("effect.malzeno.amala"):net.minecraft.client.resources.language.I18n.get("malzeno.ui.normal");
        int color=blood?0xE87898:pure?0xC5ECFF:0xBBBBBB;
        g.drawCenteredString(font,state,cx,cy-26,color);
        if(ready){
            String name=maiden?net.minecraft.client.resources.language.I18n.get("malzeno.ui.ruin"):net.minecraft.client.resources.language.I18n.get("malzeno.ui.pillar");
            String line=net.minecraft.client.resources.language.I18n.get("malzeno.ui.ready",name);
            int bandW=Math.max(READY_BANNER_WIDTH,font.width(line)+6),bandH=11;
            int bandX=cx-bandW/2,bandY=cy-42;
            g.fill(bandX,bandY,bandX+bandW,bandY+bandH,0x55301018);
            g.drawCenteredString(font,line,cx,bandY+2,0xFF8FB0);
            if(!maiden&&Math.abs(bal)<=50)g.drawCenteredString(font,net.minecraft.client.resources.language.I18n.get("malzeno.ui.end"),cx,bandY-10,0xFF7070);
        }
    }
}
