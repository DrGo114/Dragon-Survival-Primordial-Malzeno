package demo;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class MalzenoConfigScreen extends Screen {
    private static final int WHITE=0xFFFFFFFF, GOLD=0xFFFFD700, GREY=0xFFAAAAAA;
    private static boolean showHidden;
    private final int balance;
    private boolean reverse, impactFlash, draggingBar;
    private int boxX,boxY,boxW,boxH,top,view,scroll,grab;
    private final Button[] rows=new Button[12];
    private int binding=-1;

    public MalzenoConfigScreen(int balance, boolean reverse, boolean impactFlash) {
        super(Component.translatable("malzeno.panel.title"));
        this.balance=balance;
        this.reverse=reverse;
        this.impactFlash=impactFlash;
    }

    private Component label(String key,boolean on) {
        return Component.translatable("malzeno.panel."+key,Component.translatable(on?"options.on":"options.off"));
    }

    private Component direction() {
        return Component.translatable("malzeno.panel."+ (reverse?"increase":"decrease"));
    }

    private Button row(Component text, Button.OnPress action) {
        return addRenderableWidget(Button.builder(text,action).bounds(boxX+14,top,boxW-34,20).build());
    }

    @Override protected void init() {
        boxW=Math.min(460,width-24);
        boxH=Math.min(content()+54,height-16);
        boxX=(width-boxW)/2; boxY=(height-boxH)/2;
        top=boxY+44; view=Math.max(1,boxH-54); draggingBar=false;
        addRenderableWidget(Button.builder(Component.literal("×"), b -> onClose())
            .bounds(boxX+boxW-26,boxY+6,20,20).build());
        rows[0]=row(label("hidden",showHidden), b -> {
            showHidden=!showHidden;
            scroll=0;
            rebuildWidgets();
        });
        rows[1]=row(direction(), b -> {
            reverse=!reverse; b.setMessage(direction()); ConfigAction.send("reverse");
        });
        rows[2]=row(label("flash",impactFlash), b -> {
            impactFlash=!impactFlash; b.setMessage(label("flash",impactFlash)); ConfigAction.send("impactflash");
        });
        rows[3]=row(label("shield_fire",BranchKeys.shieldFire), b -> {
            BranchKeys.shieldFire=!BranchKeys.shieldFire;
            BranchKeys.save();
            b.setMessage(label("shield_fire",BranchKeys.shieldFire));
        });
        for (int i=0;i<4;i++) {
            int slot=i;
            rows[4+i]=row(BranchKeys.label(i), b -> {
                binding=slot;
                b.setMessage(Component.translatable("malzeno.panel.listen"));
            });
        }
        rows[8]=row(Component.translatable("malzeno.panel.reset_keys"), b -> {
            BranchKeys.reset();
            rebuildWidgets();
        });
        for(int i=9;i<=10;i++) {
            boolean guitar=i==10;
            rows[i]=row(EmoteMusic.label(guitar), b -> {
                EmoteMusic.cycle(guitar, Screen.hasShiftDown() ? -1 : 1);
                b.setMessage(EmoteMusic.label(guitar));
            });
        }
        rows[rows.length-1]=row(label("probe",Diag.enabled()), b -> {
            Diag.setEnabled(!Diag.enabled());
            b.setMessage(label("probe",Diag.enabled()));
        });
        moveTo(scroll);
    }

    private int content(){ return 26*rows.length+(showHidden?36+moves(null,0):28); }
    private int limit(){ return Math.max(0,content()-view); }
    private int barX(){ return boxX+boxW-10; }
    private int thumb(){ return Math.max(14,view*view/content()); }
    private int barY(){ return top+scroll*(view-thumb())/Math.max(1,limit()); }
    private void moveTo(int value){
        scroll=Math.clamp(value,0,limit());
        for(int i=0;i<rows.length;i++){
            Button b=rows[i];
            int y=top+26*i-scroll;
            b.setY(y);
            b.visible=y>=top && y+20<=top+view;
            if(!b.visible && getFocused()==b) setFocused(null);
        }
    }

    @Override public boolean keyPressed(int key,int scan,int mods){
        if(binding>=0){
            if(key==-1) return true;
            if(key!=256) BranchKeys.bind(binding,com.mojang.blaze3d.platform.InputConstants.getKey(key,scan));
            binding=-1;
            rebuildWidgets();
            return true;
        }
        if(limit()>0 && (key==266 || key==267)){
            moveTo(scroll+(key==266?-1:1)*Math.max(26,view-26));
            return true;
        }
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(binding>=0)return true;
        if(limit()==0 || dy==0)return super.mouseScrolled(x,y,dx,dy);
        moveTo(scroll-(int)Math.copySign(Math.max(1,Math.round(Math.abs(dy)*26)),dy));
        return true;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(binding>=0){
            BranchKeys.bind(binding,com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(button));
            binding=-1;
            rebuildWidgets();
            return true;
        }
        if(button==0 && limit()>0 && x>=barX()-4 && x<=barX()+7 && y>=top && y<top+view){
            draggingBar=true;
            grab=y>=barY()&&y<barY()+thumb()?(int)y-barY():thumb()/2;
            dragTo(y);
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    private void dragTo(double y){
        moveTo((int)Math.round((y-top-grab)*limit()/Math.max(1,view-thumb())));
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(draggingBar && button==0){dragTo(y);return true;}
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        draggingBar=false;
        return super.mouseReleased(x,y,button);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float dt){}
    @Override public void render(GuiGraphics g,int x,int y,float dt){
        g.fill(0,0,width,height,0x99000000);
        g.fill(boxX-1,boxY-1,boxX+boxW+1,boxY+boxH+1,WHITE);
        g.fill(boxX,boxY,boxX+boxW,boxY+boxH,0xFF101010);
        g.drawCenteredString(font,title,width/2,boxY+10,WHITE);
        g.drawString(font,Component.translatable("malzeno.panel.balance",(balance>0?"+":"")+balance),boxX+14,boxY+26,GOLD);
        g.fill(boxX+12,top-6,boxX+boxW-12,top-5,0x55FFFFFF);
        if(limit()>0){
            g.fill(barX(),top,barX()+4,top+view,0xFF444444);
            g.fill(barX(),barY(),barX()+4,barY()+thumb(),GOLD);
        }
        rows[rows.length-1].setMessage(label("probe",Diag.enabled()));
        super.render(g,x,y,dt);
        g.enableScissor(boxX+10,top,boxX+boxW-14,top+view);
        int pos=top+26*rows.length-scroll;
        g.drawString(font,Component.translatable("malzeno.panel.local"),boxX+16,pos,GREY);
        g.drawString(font,"logs/malzeno-diag.log",boxX+16,pos+13,Diag.enabled()?GOLD:GREY);
        if(showHidden)moves(g,pos+32);
        g.disableScissor();
    }


    private void category(GuiGraphics g, int y, String text) {
        g.drawString(font, text, boxX + 18, y, GOLD, true);
        g.fill(boxX + 18, y + 10, boxX + boxW - 18, y + 11, 0x66FFD700);
    }

    private int moves(GuiGraphics g,int y){
        for(String key:new String[]{"dragon","rise","cross","supers","tide","misogi","maiden","shadow","stomp","drill"}){
            String label=net.minecraft.client.resources.language.I18n.get("malzeno.ui."+key);
            if(key.equals("dragon")||key.equals("maiden")){
                if(g!=null)category(g,y,label);
                y+=18;
                continue;
            }
            if(!key.equals("supers")){
                String command=switch(key){
                    case "rise","shadow" -> "↓ ↑";
                    case "drill" -> "← → + R + L";
                    default -> net.minecraft.client.resources.language.I18n.get("malzeno.ui."+key+"_input");
                };
                var line=Component.literal(label).append(Component.literal(command).withStyle(net.minecraft.ChatFormatting.GOLD));
                for(var part:font.split(line,Math.max(40,boxW-40))){
                    if(g!=null)g.drawString(font,part,boxX+18,y,WHITE);
                    y+=12;
                }
            }
            for(var part:font.split(Component.translatable("malzeno.ui.tip."+key),Math.max(40,boxW-40))){
                if(g!=null)g.drawString(font,part,boxX+18,y,GREY);
                y+=11;
            }
            y+=7;
        }
        return y;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
