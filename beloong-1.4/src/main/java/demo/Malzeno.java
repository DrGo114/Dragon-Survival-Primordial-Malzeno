package demo;
import com.google.gson.*;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.datafixers.util.Either;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.registry.attachments.MagicData;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.upgrade.ExperiencePointsUpgrade;
import by.dragonsurvivalteam.dragonsurvival.common.codecs.ability.animation.*;
import by.dragonsurvivalteam.dragonsurvival.network.animation.SyncAbilityAnimation;
import net.minecraft.commands.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.io.*;
import java.util.*;

@Mod("malzeno")
public class Malzeno {
 static{
  try{
   var ml=net.neoforged.fml.ModList.get();
   String ds=ml.getModFileById("dragonsurvival").versionString();
   String gl=ml.getModFileById("geckolib").versionString();
   String self=ml.getModContainerById("malzeno").map(c->c.getModInfo().getVersion().toString()).orElse("?");
   if(Diag.enabled()) Diag.log("[Malzeno] self="+self+" dragonSurvival="+ds+" geckoLib="+gl);
  }catch(Throwable t){Diag.warn("[Malzeno] 版本自检失败: "+t);}
 }
 static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("malzeno");
 static final net.neoforged.neoforge.registries.DeferredItem<Item> BUNNY_DANGO=ITEMS.register("bunny_dango",()->food(1.2f));
 static final net.neoforged.neoforge.registries.DeferredItem<Item> INACTIVE_QURIO=ITEMS.register("inactive_qurio",()->food(1.2f));
 static Item food(float sat){return new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(6).saturationModifier(sat).build()));}
 static volatile Map<String,JsonObject> skills=new HashMap<>();
 static final Map<ServerPlayer,State> states=new WeakHashMap<>();
 static final double NUKE_HEIGHT=5.0;    // 球心离地高度
 static final double NUKE_RADIUS=30.0;   // 半径（格）
 static final double TERROR_RADIUS=20.0; // 恐惧震慑半径，与灭亡之歌一致
 static final float TERROR_CHANCE=0.65f; // 占位概率
 static final int TERROR_TICKS=200;      // 10 秒
 /** 强化形态切换的落地动画：动画做好后只改这两个常量。 */
 static final String EMP_LANDING_GIRL="Skill1_DragonToGirl_SP";
 static final String EMP_LANDING_DRAGON="Skill6_Henshin_Super_Herald_Landing_SP";
 static class State {
  String action="",form="normal",hold="",shieldPose="",sentReady=""; boolean empowered,veinSuper,holdEmpower,terminatedThisCast,testSuper; boolean charged,bloodCdProc; java.util.Set<String> castClaims=new java.util.HashSet<>(); java.util.Set<UUID> chargedEcho=new java.util.HashSet<>(); String chargingBranch=""; long branchChargeStart=0; String branchSide=""; Vec3 flashTarget; String flashPhase=""; boolean flashHover; String gunAnim=""; long gunFireUntil=0;
  String dashSkill=""; Vec3 dashDir=Vec3.ZERO,dashPrev=Vec3.ZERO; double dashSpeed=0,dashRemaining=0; float dashDamage=0; boolean dashInvuln=false; long dashUntil=0; java.util.Set<UUID> dashHits=new java.util.HashSet<>(); double superLift,groundY; long invulnUntil; long castStart; String superForm=""; java.util.Set<String> veinKeys=new java.util.HashSet<>(); int guardStart; List<MobEffectInstance> transmitted=List.of(); Set<UUID> launched=new HashSet<>(); int age,holdTick,guard,fxOrdinal,fxWindow=-1; long lastHold,transformEnd;
  float attackArcMultiplier=1f,guardArcMultiplier=1f,dashArcMultiplier=1f;
  int superArcStacks=-1;
  double superDragonGrowth=FormIds.DRAGON_MIN_GROWTH;
  record Echo(UUID target,float amount,long due,String action,long castId,float arcMultiplier,boolean reward){} List<Combat.Wave> waves=new ArrayList<>(); List<Echo> delayed=new ArrayList<>(); boolean aggressive,throwCancelled; Vec3 dashOrigin; int guardUntil; boolean guardLatch; Entity carried; float healed;
  net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim;
  Map<String,Long> available=new HashMap<>(); Map<Integer,Set<UUID>> hits=new HashMap<>();
 }
 public Malzeno(IEventBus bus,net.neoforged.fml.ModContainer container){

  FinanceThrow.register(container);Finance.register();
  HookRecipe.register(bus);
  MaidenArms.register();
  ITEMS.register(bus); CreativeTabs.register(bus); Assets.register(bus);bus.addListener(BranchReady::register);bus.addListener(HiddenAction::register);bus.addListener(HiddenState::register);bus.addListener(OpenConfig::register);bus.addListener(ConfigAction::register);bus.addListener(VisualSync::register);TaczCompat.register();bus.addListener(ImpactFlash::register);bus.addListener(VeinSync::register);bus.addListener(ScreenFx::register);bus.addListener(BoneFx::register);bus.addListener(SignDelivery::register); Combat.register();
  try(var stream=Malzeno.class.getResourceAsStream("/data/malzeno/combat/skills.json")){
   var config=JsonParser.parseReader(new InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
   skills=Tuning.readSkills(config);
   DragonDamage.configure(config.getAsJsonObject("dragon_damage"));
  }catch(IOException e){throw new UncheckedIOException(e);}
  var b=NeoForge.EVENT_BUS;b.addListener(Tuning::add);b.addListener(this::commands);b.addListener(this::tick);b.addListener(this::sizeLog);b.addListener(this::damage);b.addListener(this::ate);
 }
 static State state(ServerPlayer p){return states.computeIfAbsent(p,k->{State s=new State();s.transformEnd=p.getPersistentData().getLong("mz_transform_end");s.empowered=s.transformEnd>p.level().getGameTime()&&p.getPersistentData().getInt("mz_balance")!=0;return s;});}
 static void clampMaidenGrowth(ServerPlayer p){
  var handler=DragonStateProvider.getData(p);
  if(handler.getGrowth()>FormIds.MAIDEN_MAX_GROWTH)handler.setGrowth(p,FormIds.MAIDEN_MAX_GROWTH);
  if(handler.getDesiredGrowth()>FormIds.MAIDEN_MAX_GROWTH)handler.setDesiredGrowth(p,FormIds.MAIDEN_MAX_GROWTH);
 }
 static String species(Player p){return FormIds.species(p);}
 static String casting(Player p){var a=MagicData.getData(p).getCurrentlyCasting();return a==null?"":a.location().toString();}
 static void msg(ServerPlayer p,String key,Object... args){p.displayClientMessage(Component.translatable("malzeno.ui."+key,args),true);}
 static void sound(ServerPlayer p,String s){String id=(s.contains(":")?s:"malzeno:"+s).toLowerCase(java.util.Locale.ROOT);p.level().playSound(null,p.blockPosition(),SoundEvent.createVariableRangeEvent(ResourceLocation.parse(id)),SoundSource.PLAYERS,1,1);}
 /** 统一冷却写入口：既记我们自己的表，也同步给 DS，让技能栏上的冷却读条真的动。 */
 static void cd(ServerPlayer p,String key,int ticks){
  state(p).available.put(key,p.level().getGameTime()+ticks);
  try{
   String full=key.contains(":")?key:"malzeno:"+key;
   var magic=MagicData.getData(p);
   for(var e:magic.getAbilities().entrySet())
    if(e.getKey().location().toString().equals(full)){e.getValue().setCooldown(ticks);break;}
   // 客户端 HUD 读的是同步下来的那份数据，不发包它不会变暗
   PacketDistributor.sendToPlayer(p,new by.dragonsurvivalteam.dragonsurvival.network.magic.SyncMagicData(magic.serializeNBT(p.registryAccess())));
  }catch(Throwable ignore){}
 }
 /** 古龙核爆：以施法者上方 5 格为球心、半径 20 的球形判定，球内所有生物吃满伤害并被向外抛飞。 */
 /** 两套变身序列同时播放（都跟随施法者）。 */
 static void bothParticles(ServerPlayer p,Vec3 at,double lift){
  boolean blood=state(p).form.equals("blood_erosion")||p.hasEffect(Assets.BLOOD);
  if(blood)Assets.particle(p,"blood_bat_swarm",at,new Vec3(p.getId(),lift,0));
  else Assets.particle(p,"amala_convergence",at,new Vec3(p.getId(),lift,0));
 }
 static void terror(ServerPlayer p){
  try{
   Vec3 c=p.position();
   var box=new net.minecraft.world.phys.AABB(c.x-TERROR_RADIUS,c.y-TERROR_RADIUS,c.z-TERROR_RADIUS,
       c.x+TERROR_RADIUS,c.y+TERROR_RADIUS,c.z+TERROR_RADIUS);
   for(var e:p.serverLevel().getEntitiesOfClass(LivingEntity.class,box,x->x!=p&&x.isAlive()&&Combat.hostile(p,x)))
    if(e.position().distanceTo(c)<=TERROR_RADIUS
        &&e.getType()!=net.minecraft.world.entity.EntityType.IRON_GOLEM
        &&e.getType()!=net.minecraft.world.entity.EntityType.SNOW_GOLEM
        &&e.getType()!=net.minecraft.world.entity.EntityType.WARDEN
        &&!e.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
        &&p.getRandom().nextFloat()<TERROR_CHANCE)
     e.addEffect(new net.minecraft.world.effect.MobEffectInstance(Assets.FEAR,TERROR_TICKS,0,false,true,true));
  }catch(Throwable t){Diag.warn("[TERROR] 异常 "+t);}
 }
 static void nuke(ServerPlayer p,int arcStacks){
  try{
   Vec3 c=p.position().add(0,NUKE_HEIGHT,0);
   var box=new net.minecraft.world.phys.AABB(c.x-NUKE_RADIUS,c.y-NUKE_RADIUS,c.z-NUKE_RADIUS,
       c.x+NUKE_RADIUS,c.y+NUKE_RADIUS,c.z+NUKE_RADIUS);
   var level=p.serverLevel();
   // 爆点：球心一个大爆 + 球面上散布小爆，用来交代体积
   level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER,c.x,c.y,c.z,1,0,0,0,0);
   Vfx.nukeBurst(p,c.x,c.y,c.z);
   // One snapshot for the whole blast, even if the first hit heals the caster.
   float dmg=p.getMaxHealth()*ArcbladeCycle.superMultiplier(arcStacks);
   var type=p.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
       .getHolderOrThrow(DamageTypesCB.EXTINCTION_SONG);
   for(var e:level.getEntitiesOfClass(LivingEntity.class,box,x->Combat.hostile(p,x))){
    if(e.position().distanceTo(c)>NUKE_RADIUS)continue;
    var src=new net.minecraft.world.damagesource.DamageSource(type,p);
    boolean marked=e.hasEffect(Assets.SUN_MARK)||e.hasEffect(Assets.MOON_MARK);
    e.hurt(src,marked?dmg*1.35f:dmg);
    if(marked){
     e.removeEffect(Assets.SUN_MARK);e.removeEffect(Assets.MOON_MARK);
     Combat.syncMarks(e);
    }
    Vec3 dir=e.position().subtract(c);
    if(dir.lengthSqr()<1e-4)dir=new Vec3(0,1,0); else dir=dir.normalize();
    push(e,dir.scale(2.2).add(0,1.1,0));
   }
  }catch(Throwable t){Diag.warn("[NUKE] 异常 "+t);}
 }
 static int flash(ServerPlayer p,int ticks){
  PacketDistributor.sendToPlayer(p,new ImpactFlash(ticks));
  p.displayClientMessage(net.minecraft.network.chat.Component.translatable("malzeno.ui.debug_flash",ticks),false);
  return 1;
 }
 static final int VEIN_MAX=6;
 static int vein(ServerPlayer p){return p.getPersistentData().getInt("mz_vein");}
 static void vein(ServerPlayer p,int n){
  int v=Math.clamp(n,0,VEIN_MAX);
  if(p.getPersistentData().getInt("mz_vein")!=v){p.getPersistentData().putInt("mz_vein",v);syncHud(p);}
 }
 static void syncHud(ServerPlayer p){
  try{PacketDistributor.sendToPlayer(p,new VeinSync(vein(p),bal(p),form(p),state(p).empowered));}catch(Throwable t){}
 }
 /** 只认主动技能的伤害：同一释放实例里的同一 tick 只给 1 点（AOE 多目标不重复）。 */
 static void chargeVein(ServerPlayer p){
  State s=state(p);
  if(s.action.isEmpty())return;
  chargeVein(p,s.action+":"+s.age);
 }
 /** 延迟伤害/投射物用显式 key 结算，避免脱手后丢充能。 */
 static void chargeVein(ServerPlayer p,String key){
  State s=state(p);
  if(!s.empowered||vein(p)>=VEIN_MAX)return;
  if(s.veinSuper)return;
  if(!s.veinKeys.add(key))return;
  int before=vein(p);vein(p,before+1);
  if(before<VEIN_MAX&&vein(p)>=VEIN_MAX)sound(p,"minecraft:block.amethyst_block.chime");
 }
 static int bal(ServerPlayer p){return p.getPersistentData().getInt("mz_balance");}
 static void balForce(ServerPlayer p,int v){
  int old=bal(p);
  boolean flipped=old!=0&&v!=0&&Integer.signum(old)!=Integer.signum(v);
  if(flipped){
   p.removeEffect(Assets.BLOOD);p.removeEffect(Assets.AMALA);
   State s=state(p);s.transformEnd=0;p.getPersistentData().remove("mz_transform_end");
  }
  p.getPersistentData().putInt("mz_balance",Math.clamp(v,-100,100));
  if(v==0||flipped)BloodAwakening.clearHealthBonus(p);
  syncHud(p);
 }
 static boolean passive(ServerPlayer p,String id){
  try{
   for(var e:MagicData.getData(p).getAbilities().entrySet()){
    var loc=e.getKey().location();
    if(loc.getNamespace().equals("malzeno")&&loc.getPath().equals(id))return e.getValue().level()>0;
   }
  }catch(Throwable t){}
  return false;
 }
 static void bal(ServerPlayer p,int n){
  int cur=p.getPersistentData().getInt("mz_balance");
  int v=Math.clamp(n,-100,100);
  // 残日与皎月：白天平衡值下降更快，夜晚上升更快（每次变动 ±2）
  if(passive(p,"sun_and_moon")){
   if(v<cur&&p.level().isDay())v=Math.max(-100,v-2);
   else if(v>cur&&!p.level().isDay())v=Math.min(100,v+2);
  }
  if((cur<0&&v>0)||(cur>0&&v<0)){
   if(Diag.enabled()) Diag.log("[MZBAL] cur="+cur+" want="+n+" crossBlocked form="+form(p));
   v=0;
  }
  if(cur!=v)p.getPersistentData().putInt("mz_balance",v);
  if(v==0)BloodAwakening.clearHealthBonus(p);
  syncHud(p);
 }
 static boolean negative(ServerPlayer p){return p.isShiftKeyDown()!=p.getPersistentData().getBoolean("mz_reverse");}
 static java.util.Set<String> maidenAnims;
 static boolean hasMaidenAnim(String n){
  if(maidenAnims==null){maidenAnims=new java.util.HashSet<>();try(var r=Malzeno.class.getResourceAsStream("/assets/malzeno/animations/maiden.json")){var obj=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(r,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();for(var k:obj.getAsJsonObject("animations").keySet())maidenAnims.add(k);}catch(Throwable t){}}
  return maidenAnims.contains(n);
 }
 static void setGunAnim(ServerPlayer p,State s,String next,boolean allowStop){
  String prev=s.gunAnim;
  if(java.util.Objects.equals(prev,next))return;
  s.gunAnim=next;
  if(next==null||next.isEmpty()){
   if(allowStop&&prev!=null&&prev.startsWith("tac:"))
    net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,
      new by.dragonsurvivalteam.dragonsurvival.network.animation.StopAbilityAnimation(p.getId()));
   return;
  }
  anim(p,next,AnimationType.LOOPING);
  if(Diag.enabled()) Diag.log("[MZTAC] "+next);
 }
 static String gunClip(String state,String type,String id){
  String family="pistol".equals(type)?"pistol":"rpg".equals(type)?"rpg":"rifle";
  String n="tac:"+state+"$"+id;
  if(hasMaidenAnim(n))return n;
  n="tac:"+state+":"+family;
  if(hasMaidenAnim(n))return n;
  n="tac:"+state+":rifle";
  if(hasMaidenAnim(n))return n;
  n="tac:hold$"+id;
  return hasMaidenAnim(n)?n:"";
 }
 static void updateGunAnim(ServerPlayer p,State s){
  if(!species(p).equals(FormIds.MAIDEN)||!s.action.isEmpty()){setGunAnim(p,s,"",true);s.gunFireUntil=0;return;}
  if(!TaczCompat.present()){setGunAnim(p,s,"",true);return;}
  net.minecraft.world.item.ItemStack st=p.getMainHandItem();
  String type=TaczCompat.gunType(st);
  if(type==null){setGunAnim(p,s,"",true);s.gunFireUntil=0;return;}
  String id=TaczCompat.gunId(st);
  boolean firing=p.level().getGameTime()<s.gunFireUntil;
  String state=TaczCompat.reloading(p)?"reload":p.isSprinting()?"run":(TaczCompat.aiming(p)?"aim":"hold")+(firing?":fire":"");
  String name=gunClip(state,type,id);
  if(name.isEmpty()&&firing)name=gunClip(TaczCompat.aiming(p)?"aim":"hold",type,id);
  setGunAnim(p,s,name,true);
 }
 static final net.minecraft.resources.ResourceLocation REACH_ID=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("malzeno","primordial_reach");
 static void reach(ServerPlayer p){
  var level=p.serverLevel();
  var ent=net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.getHolder(net.minecraft.resources.ResourceLocation.parse("minecraft:player.entity_interaction_range")).orElse(null);
  var block=net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.getHolder(net.minecraft.resources.ResourceLocation.parse("minecraft:player.block_interaction_range")).orElse(null);
  double amount=species(p).equals(FormIds.PRIMORDIAL)?Math.clamp(0.02*DragonStateProvider.getData(p).getGrowth(),0.8,5.0):0.0;
  applyReach(p,ent,amount);applyReach(p,block,amount);
 }
 static void applyReach(ServerPlayer p,net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> holder,double amount){
  if(holder==null)return;var attr=p.getAttribute(holder);if(attr==null)return;
  var old=attr.getModifier(REACH_ID);if(old!=null)attr.removeModifier(REACH_ID);
  if(amount>0)attr.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(REACH_ID,amount,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
 }
 static float damageScale(ServerPlayer p){
  return DragonDamage.growthDamageScale(DragonDamage.growth(p));
 }
    /** 新主龙龙息射程基准（格）：5 / 5→8 / 8→11 / 11→14 / 14→17 / 17。 */
    static double breathRange(ServerPlayer p) {
        double growth = DragonStateProvider.getData(p).getGrowth();
        if (growth < 50.0) return 5.0;
        if (growth < 100.0) return 5.0 + 3.0 * (growth - 50.0) / 50.0;
        if (growth < 150.0) return 8.0 + 3.0 * (growth - 100.0) / 50.0;
        if (growth < 200.0) return 11.0 + 3.0 * (growth - 150.0) / 50.0;
        if (growth < 250.0) return 14.0 + 3.0 * (growth - 200.0) / 50.0;
        return 17.0;
    }

    /** 当前技能窗口的射程基准；开膛枪第 0 段是翅膀，第 1 段起是尾巴。 */
    static double skillRange(ServerPlayer p, String action, int window) {
        double breath = breathRange(p);
        return switch (action) {
            case "heart_stab" -> form(p).equals("amala") ? breath + 1.35 : breath;
            case "hagun_slash" -> Math.max(1.5, breath - 1.5);
            case "ruin_burst" -> breath * 0.75;
            case "ripper_lance" -> window == 0 ? breath * 0.75 : breath;
            case "flash_strike" -> breath * 0.75;
            default -> breath;
        };
    }

    /** 成人躯体为 1.0；所有技能特效按实际碰撞盒高度等比缩放。 */
    static float effectScale(ServerPlayer p) {
        return (float) Math.max(.55, Math.min(2.5, p.getBbHeight() / 2.4));
    }

    static boolean hasReferenceRange(String action) {
        return switch (action) {
            case "heart_stab", "hagun_slash", "ruin_burst", "ripper_lance", "flash_strike" -> true;
            default -> false;
        };
    }

    /** 开膛枪掀翼段额外向后覆盖前半身。 */
    private static boolean lanceBackCover(ServerPlayer p, LivingEntity target, double range) {
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1e-6) return false;
        flat = flat.normalize();
        double back = Math.max(0.75, range * 0.35);
        Vec3 center = p.position().add(0, p.getBbHeight() * 0.5, 0).subtract(flat.scale(back));
        var box = new net.minecraft.world.phys.AABB(center, center).inflate(back, p.getBbHeight() * 0.5, back);
        return box.intersects(target.getBoundingBox());
    }

 static void cutOtherCooldowns(ServerPlayer p,String action,int ticks){
  String self=(action.equals("heart_stab")||action.equals("hagun_slash"))?"malzeno:blade":"malzeno:shield";
  java.util.List<String> keys=new java.util.ArrayList<>(java.util.List.of(
   "malzeno:blade","malzeno:shield","malzeno:moonlight_sonata","malzeno:sunset_slash",
   "malzeno:power_release","malzeno:throw","malzeno:mirror_stance","malzeno:maiden",
   "malzeno:back_to_dragon","malzeno:flash_strike"));
  keys.remove(self);
  long now=p.level().getGameTime();State s=state(p);
  for(String k:keys){
   long cur=s.available.getOrDefault(k,0L);
   if(cur>now)s.available.put(k,Math.max(now,cur-ticks));
   if(k.startsWith("malzeno:")){
    String bare=k.substring("malzeno:".length());
    cur=s.available.getOrDefault(bare,0L);
    if(cur>now)s.available.put(bare,Math.max(now,cur-ticks));
   }
  }
  reduceDs(p,keys.toArray(String[]::new),ticks);
  FinanceThrow.shortenCooldowns(p,ticks);
 }
 static void anim(ServerPlayer p,String n){anim(p,n,AnimationType.PLAY_ONCE);}
 /** 只占用局部骨骼的技能走 BREATH 层，基础动作（走路/飞行/下蹲）不会被顶掉。
  *  Skill1 六变体只写翅膀；投掷三段只写右前腿+前爪+BreathSource。 */
 static AnimationLayer layerForClip(String n){
  if(n.startsWith("Skill1_HeartStab_")||n.startsWith("Skill1_HagunSlash_"))return AnimationLayer.BREATH;
  return switch(n){
   case "SpecialSkill_Through","SpecialSkill_Through_Hold","SpecialSkill_Through_Carry"->AnimationLayer.BREATH;
   default->n.startsWith("tac:")?AnimationLayer.BREATH:AnimationLayer.BASE;
  };
 }
 @Deprecated static boolean wingOnly(String n){return layerForClip(n)==AnimationLayer.BREATH;}
 static void anim(ServerPlayer p,String n,AnimationType t){if(n.isEmpty())return;
  if(Diag.enabled() && (layerForClip(n)!=AnimationLayer.BASE||n.startsWith("SpecialSkill_"))) Diag.log("[SEND] "+n+" layer="+layerForClip(n).name());PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new VisualSync(p.getId(),n,p.level().getGameTime(),bal(p)));PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new SyncAbilityAnimation(p.getId(),t,Either.right(new SimpleAbilityAnimation(n,layerForClip(n),2,false,false))));}
 static void command(ServerPlayer p,String s){p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2).withSuppressedOutput(),s);}
 static void grantInvuln(ServerPlayer p,int seconds){
  State s=state(p);long u=p.level().getGameTime()+seconds*20L;
  if(u>s.invulnUntil)s.invulnUntil=u;
  p.setInvulnerable(true);
 }
 static void skillKill(ServerPlayer p){
  State s=state(p);
  if(s.invulnUntil<=0)return;
  s.invulnUntil+=40L;
  p.setInvulnerable(true);
 }
 static void cutAllCooldowns(ServerPlayer p,int ticks){
  State s=state(p);long now=p.level().getGameTime();
  String[] keys=new String[]{"malzeno:blade","malzeno:shield","blade","shield","moonlight_sonata","sunset_slash","power_release","throw","mirror_stance","maiden","back_to_dragon","flash_strike"};
  for(String k:keys){
   long cur=s.available.getOrDefault(k,0L);
   if(cur>now)s.available.put(k,Math.max(now,cur-ticks));
  }
  reduceDs(p,keys,ticks);
  FinanceThrow.shortenCooldowns(p,ticks);
 }
 static void reduceDs(ServerPlayer p,String[] keys,int ticks){
  try{
   var magic=MagicData.getData(p);boolean changed=false;
   for(var e:magic.getAbilities().entrySet()){
    String id=e.getKey().location().toString();
    for(String k:keys){
     if((k.contains(":")?k:"malzeno:"+k).equals(id)){
      int c=e.getValue().cooldown();
      if(c>0){e.getValue().setCooldown(Math.max(0,c-ticks));changed=true;}
      break;
     }
    }
   }
   if(changed)PacketDistributor.sendToPlayer(p,new by.dragonsurvivalteam.dragonsurvival.network.magic.SyncMagicData(magic.serializeNBT(p.registryAccess())));
  }catch(Throwable ignore){}
 }
 static void cutCooldown(ServerPlayer p,String key,int ticks){
  State s=state(p);long now=p.level().getGameTime();long cur=s.available.getOrDefault(key,0L);
  if(cur>now)s.available.put(key,Math.max(now,cur-ticks));
  reduceDs(p,new String[]{key},ticks);
 }
 static final String SAVED_GRAVITY="mz_skill_previous_no_gravity";
 static void beginSkillHover(ServerPlayer p){var d=p.getPersistentData();if(!d.contains(SAVED_GRAVITY))d.putBoolean(SAVED_GRAVITY,p.isNoGravity());p.setNoGravity(true);}
 static void restoreSkillGravity(ServerPlayer p){var d=p.getPersistentData();if(!d.contains(SAVED_GRAVITY))return;p.setNoGravity(d.getBoolean(SAVED_GRAVITY));d.remove(SAVED_GRAVITY);}
 static void liftEntity(ServerPlayer p,double d){
  State s=state(p);
  if(s.superLift!=0)return;
  s.groundY=p.getY();s.superLift=d;beginSkillHover(p);
  p.teleportTo(p.getX(),s.groundY+d,p.getZ());
 }
 static void descendEntity(ServerPlayer p,double target){
  State s=state(p);
  if(s.superLift==0)return;
  if(Math.abs(target-s.superLift)<1e-4)return;
  p.teleportTo(p.getX(),s.groundY+target,p.getZ());
  s.superLift=target;
 }
 static void dropEntity(ServerPlayer p){
  State s=state(p);
  if(s.superLift==0)return;
  p.teleportTo(p.getX(),s.groundY,p.getZ());
  s.superLift=0;restoreSkillGravity(p);
 }
 static void clearTestSuper(ServerPlayer p){State s=state(p);ArcbladeCycle.finishSuper(p,s);s.testSuper=false;s.empowered=false;s.veinSuper=false;s.superForm="";s.holdEmpower=false;p.removeEffect(Assets.BLOOD);p.removeEffect(Assets.AMALA);bal(p,0);p.getPersistentData().remove("mz_transform_end");s.transformEnd=0;vein(p,0);syncHud(p);}
 static void forceCast(ServerPlayer p,boolean ruin,boolean blood){
  State s=state(p);
  int arcStacks=ArcbladeCycle.currentStacks(p);
  s.superDragonGrowth=FormIds.PRIMORDIAL.equals(species(p))?DragonDamage.growth(p)
    :Math.clamp(p.getPersistentData().getCompound("mz_form_growth").getDouble(FormIds.PRIMORDIAL),
      FormIds.DRAGON_MIN_GROWTH,FormIds.DRAGON_MAX_GROWTH);
  try{
   if(ruin){if(!species(p).equals(FormIds.PRIMORDIAL))switchForm(p,FormIds.PRIMORDIAL);}
   else{if(!species(p).equals(FormIds.MAIDEN))switchForm(p,FormIds.MAIDEN);}
  }catch(Throwable t){}
  s.empowered=true;s.veinSuper=true;s.terminatedThisCast=false;s.holdEmpower=false;s.testSuper=true;
  s.superArcStacks=arcStacks;
  s.form=blood?"blood_erosion":"amala";
  // 测试用：直接把强化 buff 与平衡值铺好，让客户端材质层也能走同一条路径
  p.removeEffect(Assets.BLOOD);p.removeEffect(Assets.AMALA);
  balForce(p,blood?-100:100);
  s.transformEnd=p.level().getGameTime()+4000;
  p.getPersistentData().putLong("mz_transform_end",s.transformEnd);
  p.addEffect(new net.minecraft.world.effect.MobEffectInstance(blood?Assets.BLOOD:Assets.AMALA,4000,0,false,false,true));
  if(ruin){s.action="landing_dragon";s.age=0;}
  else{s.action="landing_girl";s.age=0;}
  msg(p,ruin?"fr":"fp");
  syncHud(p);
 }
 int grantFinance(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c,int seconds,int level)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  var p=c.getSource().getPlayerOrException();
  String key=com.mojang.brigadier.arguments.StringArgumentType.getString(c,"effect");
  if(!Finance.grant(p,key,seconds,level)){p.displayClientMessage(net.minecraft.network.chat.Component.translatable("malzeno.ui.unknown",key),false);return 0;}
  p.displayClientMessage(net.minecraft.network.chat.Component.translatable("effect.malzeno."+key)
   .append(net.minecraft.network.chat.Component.literal(" §7"+seconds+"s Lv"+level))
   .append(net.minecraft.network.chat.Component.literal("\n"))
   .append(net.minecraft.network.chat.Component.translatable("effect.malzeno."+key+".description")
    .withStyle(net.minecraft.ChatFormatting.GRAY)),false);
  return 1;
 }

 void commands(RegisterCommandsEvent e){
  // 调试：龙脉 / 平衡值 / 强化 / 形态（仅 OP 2，生存模式不暴露）
  e.getDispatcher().register(Commands.literal("mzvein").requires(c->c.hasPermission(2))
   .then(Commands.argument("n",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0,6)).executes(c->{
    var p=c.getSource().getPlayerOrException();vein(p,com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"n"));
    p.displayClientMessage(net.minecraft.network.chat.Component.translatable("malzeno.ui.veins",vein(p)),true);return 1;})));
  e.getDispatcher().register(Commands.literal("mzfix").requires(c->c.hasPermission(2)).executes(c->{
    var p=c.getSource().getPlayerOrException();
    State st=state(p);st.flashHover=false;st.superLift=0;st.action="";st.age=0;
    restoreSkillGravity(p);p.setNoGravity(false);push(p,Vec3.ZERO);p.fallDistance=0;
    p.displayClientMessage(net.minecraft.network.chat.Component.translatable("malzeno.ui.clear"),true);
    if(Diag.enabled()) Diag.log("[MZFIX] cleared noGravity entity="+p.getId());
    return 1;}));
  e.getDispatcher().register(Commands.literal("mzbal").requires(c->c.hasPermission(2))
   .then(Commands.argument("n",com.mojang.brigadier.arguments.IntegerArgumentType.integer(-100,100)).executes(c->{
    var p=c.getSource().getPlayerOrException();balForce(p,com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"n"));
    p.displayClientMessage(net.minecraft.network.chat.Component.translatable("malzeno.ui.bal",bal(p)),true);return 1;})));
  e.getDispatcher().register(Commands.literal("mzpower").requires(c->c.hasPermission(2))
   .then(Commands.argument("n",com.mojang.brigadier.arguments.IntegerArgumentType.integer(-1,1)).executes(c->{
    var p=c.getSource().getPlayerOrException();int n=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"n");
    p.removeEffect(Assets.BLOOD);p.removeEffect(Assets.AMALA);
    if(n==0){bal(p,0);p.getPersistentData().remove("mz_transform_end");}
    else{balForce(p,n*100);p.getPersistentData().putLong("mz_transform_end",p.level().getGameTime()+999999);vein(p,0);}
    State st=state(p);st.transformEnd=p.getPersistentData().getLong("mz_transform_end");st.empowered=n!=0;syncHud(p);
    p.displayClientMessage(net.minecraft.network.chat.Component.translatable("malzeno.ui.emp",Component.translatable(n==0?"malzeno.ui.none":n>0?"effect.malzeno.amala":"effect.malzeno.blood_erosion")),true);return 1;})));
  e.getDispatcher().register(Commands.literal("mzfin").requires(c->c.hasPermission(2))
   .then(Commands.argument("effect",com.mojang.brigadier.arguments.StringArgumentType.word())
    .suggests((c,b)->{Finance.keys().forEach(b::suggest);return b.buildFuture();})
    .executes(c->grantFinance(c,30,1))
    .then(Commands.argument("seconds",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,600))
     .executes(c->grantFinance(c,com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"seconds"),1))
     .then(Commands.argument("level",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,5))
      .executes(c->grantFinance(c,com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"seconds"),
        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"level")))))));
  e.getDispatcher().register(Commands.literal("mzsuper").requires(c->c.hasPermission(2))
   .then(Commands.literal("pillar")
    .then(Commands.literal("pure").executes(c->{forceCast(c.getSource().getPlayerOrException(),false,false);return 1;}))
    .then(Commands.literal("blood").executes(c->{forceCast(c.getSource().getPlayerOrException(),false,true);return 1;})))
   .then(Commands.literal("ruin")
    .then(Commands.literal("pure").executes(c->{forceCast(c.getSource().getPlayerOrException(),true,false);return 1;}))
    .then(Commands.literal("blood").executes(c->{forceCast(c.getSource().getPlayerOrException(),true,true);return 1;}))));
  e.getDispatcher().register(Commands.literal("mzhidden")
   .then(Commands.literal("rise").executes(c->{HiddenUltimate.rise(c.getSource().getPlayerOrException());return 1;}))
   .then(Commands.literal("chord").executes(c->{HiddenUltimate.chord(c.getSource().getPlayerOrException());return 1;}))
   .then(Commands.literal("airjump").executes(c->{HiddenUltimate.airJump(c.getSource().getPlayerOrException());return 1;}))
   .then(Commands.literal("drill").executes(c->{HiddenUltimate.drill(c.getSource().getPlayerOrException());return 1;}))
   .then(Commands.literal("reset").executes(c->{HiddenUltimate.reset(c.getSource().getPlayerOrException());return 1;})));
  // 测试用：直接在自己屏幕上放一次黑白闪
  e.getDispatcher().register(Commands.literal("mzflash")
   .executes(c->flash(c.getSource().getPlayerOrException(),8))
   .then(Commands.argument("ticks",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,60))
    .executes(c->flash(c.getSource().getPlayerOrException(),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"ticks")))));
  Options.register(e);e.getDispatcher().register(Commands.literal("malzenorelease").executes(c->{Carry.cancel(c.getSource().getPlayerOrException());return 1;}));
  e.getDispatcher().register(Commands.literal("malzenocast").requires(c->c.hasPermission(2)).then(Commands.argument("skill",StringArgumentType.word()).executes(c->{var p=c.getSource().getPlayer();if(p!=null)cast(p,StringArgumentType.getString(c,"skill"));return 1;})));
  e.getDispatcher().register(Commands.literal("malzenobranch").then(Commands.argument("side",StringArgumentType.word())
   .executes(c->branchCast(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"side"),"tap"))
   .then(Commands.argument("action",StringArgumentType.word())
    .executes(c->branchCast(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"side"),StringArgumentType.getString(c,"action"))))));
 }
 static JsonObject variant(String key,String form){var a=skills.get(key).getAsJsonArray("forms");for(var v:a)if(v.getAsJsonObject().get("id").getAsString().equals(form))return v.getAsJsonObject();return a.get(0).getAsJsonObject();}
 static double chestY(net.minecraft.world.entity.Entity e){
  if(e instanceof ServerPlayer sp){
   String sp2=species(sp);
   return e.getY()+(FormIds.MAIDEN.equals(sp2)?1.15:3.2);
  }
  return e.getY()+e.getBbHeight()*0.70;
 }
 static boolean enhancementActive(ServerPlayer p){
  return p.getPersistentData().getLong("mz_transform_end")>p.level().getGameTime()&&bal(p)!=0;
 }
 static String form(ServerPlayer p){State s=state(p);if(!s.superForm.isEmpty())return s.superForm;return enhancementActive(p)?(bal(p)<0?"blood_erosion":"amala"):"normal";}
 static int chargeTicks(){return 20;}
 static void clearBranchCharge(State s){s.chargingBranch="";s.branchChargeStart=0;s.branchSide="";}
 static void start(ServerPlayer p,String key){start(p,key,false);}
 static void start(ServerPlayer p,String key,boolean charged){State s=state(p);if(s.flashHover){restoreSkillGravity(p);s.flashHover=false;}s.flashPhase="";s.flashTarget=null;s.gunAnim="";s.charged=charged;s.bloodCdProc=false;s.chargedEcho.clear();s.chargingBranch="";s.branchChargeStart=0;endDash(s);s.castStart=p.level().getGameTime();
  s.attackArcMultiplier=ArcbladeCycle.use(p,key);
  if(Set.of("maiden","back_to_dragon","power_release","landing_girl","landing_dragon").contains(key))grantInvuln(p,3);
  s.action=key;s.age=0;s.form=form(p);if(s.form.equals("blood_erosion")&&FormIds.owns(p))Passives.selfBloodblight(p,100);s.hits.clear();s.veinKeys.clear();s.transmitted=List.of();s.launched.clear();s.healed=0;s.fxOrdinal=0;s.fxWindow=-1;s.aggressive=negative(p);var v=variant(key,s.form);if(v.has("animation")&&!v.get("animation").isJsonNull())anim(p,v.get("animation").getAsString());if(s.form.equals("normal")&&species(p).equals(FormIds.PRIMORDIAL)&&!Set.of("power_release","back_to_dragon").contains(key)){int change=s.aggressive?-10:10;if(Options.level(p,"sun_and_moon")>0&&(s.aggressive?p.level().isDay():p.level().isNight()))change+=s.aggressive?-2:2;bal(p,bal(p)+change);if(s.aggressive)Passives.selfBloodblight(p,100);}}
 static void cast(ServerPlayer p,String key){
  if(HiddenUltimate.locked(p))return;
  String id=species(p);if(!FormIds.owns(id))return;State s=state(p);long now=p.level().getGameTime();
  boolean girl=id.equals(FormIds.MAIDEN);if(!key.equals("settings")&&girl!=Set.of("back_to_dragon","moonlight_sonata","sunset_slash","mirror_stance").contains(key))return;
  String cdKey=(key.equals("blade")||key.equals("shield"))?"malzeno:"+key:key;
  // 退出形态不受冷却限制：已经在无垢/血气状态时，再按一次就该回到常态
  if(key.equals("power_release")&&!form(p).equals("normal")){
   ArcbladeCycle.use(p,key);
   p.removeEffect(Assets.BLOOD);p.removeEffect(Assets.AMALA);
   s.transformEnd=0;p.getPersistentData().remove("mz_transform_end");bal(p,0);
   s.available.remove("power_release");vein(p,0);s.empowered=false;syncHud(p);
   return;
  }
  boolean slotThrow=key.equals("throw")&&FinanceThrow.enabled(p);
  if((!slotThrow&&now<s.available.getOrDefault(cdKey,0L))||!s.action.isEmpty())return;
  if((key.equals("blade")||key.equals("shield"))&&!s.hold.equals(key)){
   if(!key.equals(s.chargingBranch)){s.chargingBranch=key;s.branchChargeStart=0;s.branchSide="";}
  }
  // 2/3 技能：按住蓄力，松手再出招（照搬投掷的模型，不放预备动画）
  if(key.equals("moonlight_sonata")||key.equals("sunset_slash")){
   if(!s.hold.equals(key))s.holdTick=p.tickCount;
   s.hold=key;s.lastHold=now;
   return;
  }
  if(Set.of("blade","shield","mirror_stance","throw").contains(key)){
   if(key.equals("mirror_stance")&&!s.guardLatch){
    s.guardStart=p.tickCount;s.guardUntil=p.tickCount+guardTicks("max_hold_seconds");s.guardLatch=true;
    s.guardArcMultiplier=ArcbladeCycle.use(p,key);
   }
   if(key.equals("mirror_stance")&&girl&&!s.shieldPose.equals("mirror")){s.shieldPose="mirror";anim(p,"Skill4_ViciousBarbs_block",AnimationType.LOOPING);}
   if(key.equals("throw")&&!s.hold.equals(key)){
    if(slotThrow&&!FinanceThrow.ready(p,p.getInventory().selected)){MagicData.getData(p).stopCasting(p);return;}
    s.throwCancelled=false;s.holdTick=p.tickCount;
    // 先判定抓到没有，再只发一个循环动画（原来同一 tick 连发 Hold+Carry 会互相顶掉）
    String pose="SpecialSkill_Through_Hold";
    if(p.getMainHandItem().isEmpty()){
     s.carried=Carry.select(p);
     if(s.carried!=null){
      pose="SpecialSkill_Through_Carry";
      Carry.pauseAi(s.carried);
      msg(p,"carry",s.carried.getName());
      sound(p,"minecraft:entity.item.pickup");
     }
    }
    anim(p,pose,AnimationType.LOOPING);
   }
   if(key.equals("shield")){
    if(now<s.available.getOrDefault("malzeno:shield",0L)){MagicData.getData(p).stopCasting(p);return;}
    var flight=by.dragonsurvivalteam.dragonsurvival.registry.attachments.FlightData.getData(p);
    if(flight.areWingsSpread){flight.areWingsSpread=false;flight.sync(p);}
    String pose=!p.onGround()||p.isInWater()?"FreeState":p.isShiftKeyDown()?"Crouch":Math.hypot(p.getX()-p.xOld,p.getZ()-p.zOld)>.008?"Move":"Stand";
    if(!pose.equals(s.shieldPose)){s.shieldPose=pose;PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new SyncAbilityAnimation(p.getId(),AnimationType.LOOPING,Either.right(new SimpleAbilityAnimation("Skill2_Hold_"+pose,AnimationLayer.BASE,2,true,true))));}
   }
   if(p.tickCount%6==0&&(key.equals("blade")||key.equals("shield"))){
    String label=key.equals("blade")?"blade":"shield";
    if(key.equals(s.chargingBranch)&&!s.branchSide.isEmpty()){
     int held=Math.max(0,(int)(p.tickCount-s.branchChargeStart));int pct=(int)Math.min(100,held*100/chargeTicks());
     msg(p,pct>=100?"release":"cancel",pct+"%");
    }else msg(p,label);
   }
   s.hold=key;s.lastHold=now;return;
  }
  if(key.equals("power_release")){
   if(Math.abs(bal(p))!=100||DragonDamage.growth(p)<100){msg(p,"limit");return;}
   s.attackArcMultiplier=ArcbladeCycle.use(p,key);
   s.action=key;s.form=bal(p)<0?"blood_erosion":"amala";s.age=0;sound(p,bal(p)<0?"henshin_blood":"henshin_amala");return;
  }
  cd(p,key,skills.containsKey(key)?skills.get(key).get("cooldown_ticks").getAsInt():15);
  switch(key){
   case "settings"->{OpenConfig.send(p);}
   case "maiden"->{s.action="maiden";s.form=form(p);s.empowered=!s.form.equals("normal");s.age=0;anim(p,"Skill6_Henshin_To_GirlState");
    s.veinSuper=s.empowered&&vein(p)>=VEIN_MAX;}
    case "flash_strike"->{
     var teleport=variant(key,form(p)).getAsJsonObject("teleport");
     Vec3 hit=aimPoint(p,num(teleport,"max_distance",20));
     Vec3 dest=safeLanding(p,hit,num(teleport,"above_target",0));
     start(p,key);
     State st=state(p);st.flashPhase="move";st.flashTarget=dest;
     if(Diag.enabled()) Diag.log("[MZFLASH] form="+form(p)+" hit="+(hit!=null));
     sound(p,"sonicboom");
    }
   case "back_to_dragon","moonlight_sonata","sunset_slash"->{s.form=form(p);if(key.equals("back_to_dragon"))s.empowered=!s.form.equals("normal");
   s.veinSuper=s.empowered&&vein(p)>=VEIN_MAX;
   start(p,key);
   }
  }
 }
 static int guardTicks(String key){return Math.round(20*variant("mirror_stance","normal").getAsJsonObject("block").get(key).getAsFloat());}
 static Vec3 aimPoint(ServerPlayer p,double dist){Vec3 from=p.getEyePosition(),end=from.add(p.getLookAngle().scale(dist));return p.level().clip(new ClipContext(from,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation().subtract(p.getLookAngle().scale(.6));}
 static Vec3 safeLanding(ServerPlayer p,Vec3 hit,double above){
   Vec3 base=hit.add(0,above+0.1,0);
   for(double up=0;up<=5;up+=0.5){
    Vec3 cand=base.add(0,up,0);
    if(p.level().getWorldBorder().isWithinBounds(net.minecraft.core.BlockPos.containing(cand))
      &&p.level().noCollision(p,p.getBoundingBox().move(cand.subtract(p.position()))))return cand;
   }
   return null;
  }
  static void moveTo(ServerPlayer p,Vec3 to){if(p.level().getWorldBorder().isWithinBounds(net.minecraft.core.BlockPos.containing(to))&&p.level().noCollision(p,p.getBoundingBox().move(to.subtract(p.position()))))p.teleportTo(to.x,to.y,to.z);}
 static void xRotOf(MalzenoWave w,float pitch){w.setXRot(pitch);w.xRotO=pitch;}
 /** 以玩家为中心的球形冲击：radius 格内敌对目标。 */
 static void Area(ServerPlayer p,double radius,float damage,boolean knock){
  area(p,radius,Combat.regularDamage(damage*damageScale(p)),knock,1f);
 }
 static void area(ServerPlayer p,double radius,float damage,boolean knock,float arcMultiplier){
  var box=p.getBoundingBox().inflate(radius);
  State cast=state(p);
  for(var t:p.level().getEntitiesOfClass(LivingEntity.class,box,x->Combat.hostile(p,x))){
   if(p.distanceToSqr(t)>radius*radius)continue;
   if(!Combat.settleSkillDamage(p,t,damage,cast.action,cast.castStart,arcMultiplier))continue;
   if(knock){Vec3 d=t.position().subtract(p.position());if(d.horizontalDistanceSqr()<1e-4)d=p.getLookAngle();push(t,new Vec3(d.x,0,d.z).normalize().scale(0.9).add(0,0.55,0));}
  }
 }
 /** 朝前扇形冲击（长约 length、宽约 width），用于掀翼那一击。 */
 static void Cone(ServerPlayer p,double length,double width,float damage){
  Vec3 look=p.getLookAngle().multiply(1,0,1).normalize();
  for(var t:p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(length),x->Combat.hostile(p,x))){
   Vec3 d=t.position().subtract(p.position());
   double forward=d.x*look.x+d.z*look.z;
   if(forward<0||forward>length)continue;
   double side=Math.abs(d.x*look.z-d.z*look.x);
   if(side>width*0.5*(0.4+forward/length))continue;
   if(!Combat.deal(p,t,damage))continue;
   push(t,look.scale(0.8).add(0,0.85,0));
  }
 }
 /** 生成一枚实体剑气（平躺月牙面片）。 */
 static void spawnWave(ServerPlayer p,float damage){spawnWave(p,damage,0);}
 static void spawnWave(ServerPlayer p,float damage,int kind){spawnWave(p,damage,kind,1f);}
 static void spawnWave(ServerPlayer p,float damage,int kind,float speedMul){
  try{
   var dir=p.getLookAngle();
   var w=new MalzenoWave(p.level(),p);
   w.setPos(p.getEyePosition().add(dir.scale(0.8)));
   float yaw=(float)Math.toDegrees(Math.atan2(-dir.x,dir.z));
   float pitch=(float)Math.toDegrees(-Math.asin(Math.max(-1,Math.min(1,dir.y))));
   w.dirYaw(yaw);w.setXRot(pitch);xRotOf(w,pitch);w.setDeltaMovement(dir);
   var cfg=skills.containsKey("wave")?skills.get("wave"):null;
   int life=cfg!=null&&cfg.has("life")?cfg.get("life").getAsInt():10;
   float speed=cfg!=null&&cfg.has("speed")?cfg.get("speed").getAsFloat():0.9f;
   float radius=cfg!=null&&cfg.has("radius")?cfg.get("radius").getAsFloat():2.2f;
   var cast=state(p);
   w.setup(life,damage*cast.attackArcMultiplier,speed*speedMul,radius*effectScale(p));w.action(cast.action);w.castId(cast.castStart);
   ArcbladeCycle.captureThrow(w,cast.attackArcMultiplier);
   w.kind(kind);
   p.level().addFreshEntity(w);
  }catch(Throwable t){com.mojang.logging.LogUtils.getLogger().error("Malzeno projectile failure",t);}
 }
 /** 龙娘形态禁飞：清掉飞行状态并同步给客户端。 */
 static void killFlight(ServerPlayer p){
  try{
   var f=by.dragonsurvivalteam.dragonsurvival.registry.attachments.FlightData.getData(p);
   if(!(f.hasFlight||f.areWingsSpread||f.hasSpin)&&f.duration<=0)return;
   f.hasFlight=false;f.areWingsSpread=false;f.hasSpin=false;f.duration=0;
   f.sync(p);
  }catch(Throwable t){}
 }

 private static final ThreadLocal<ServerPlayer> MAIDEN_SWITCH = new ThreadLocal<>();

 public static boolean defersMaidenGrowthSync(Entity player) {
  return MAIDEN_SWITCH.get() == player;
 }

 private static void runFormCommand(ServerPlayer player, String target, String stage) {
  String body = bodyIdFor(player, target);
  String commandLine = "dragon " + target + " " + body + " " + stage + " @s";
  if (!target.equals(FormIds.MAIDEN)) {
   command(player, commandLine);
   return;
  }
  MAIDEN_SWITCH.set(player);
  try {
   command(player, commandLine);
  } finally {
   MAIDEN_SWITCH.remove();
  }
 }

 static String bodyIdFor(ServerPlayer p,String speciesId){
  if(FormIds.owns(speciesId))return FormIds.body(speciesId);
  try{
   var id=net.minecraft.resources.ResourceLocation.parse(speciesId);
   var key=net.minecraft.resources.ResourceKey.create(by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies.REGISTRY,id);
   var holder=p.registryAccess().registryOrThrow(by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies.REGISTRY).getHolder(key).orElse(null);
   if(holder!=null)for(var body:holder.value().bodies())return body.unwrapKey().map(k->k.location().toString()).orElse(speciesId);
  }catch(Throwable ignored){}
  return speciesId;
 }
 static boolean switchForm(ServerPlayer p,String target){
  long mzT0=System.nanoTime();
  State st=state(p);
  endDash(st);
  boolean landingSuper=st.veinSuper && (st.action.equals("maiden") || st.action.equals("back_to_dragon"));
  int outgoingArcStacks=landingSuper?ArcbladeCycle.currentStacks(p):0;
  var h=DragonStateProvider.getData(p);
  double growth=h.getGrowth();String stage=h.stageId().toString();
  var registry=p.registryAccess();var magic=MagicData.getData(p);
  var previousMagic=magic.serializeNBT(registry);
  FinanceThrow.migrateUnlock(p,previousMagic);
  var saved=p.getPersistentData().getCompound("mz_form_slots");
  var layout=previousMagic.getCompound("hotbars").getCompound(species(p)).copy();
  saved.put(species(p),layout);p.getPersistentData().put("mz_form_slots",saved);
  var formGrowth=p.getPersistentData().getCompound("mz_form_growth");
  formGrowth.putDouble(species(p),growth);p.getPersistentData().put("mz_form_growth",formGrowth);
  String targetSpecies=target;
  boolean hasTargetGrowth=formGrowth.contains(targetSpecies);
  boolean targetIsMaiden=FormIds.MAIDEN.equals(target);
  double firstGrowth=targetIsMaiden?FormIds.MAIDEN_MIN_GROWTH:Math.clamp(growth,FormIds.DRAGON_MIN_GROWTH,FormIds.DRAGON_MAX_GROWTH);
  double targetGrowth=hasTargetGrowth?formGrowth.getDouble(targetSpecies):firstGrowth;
  targetGrowth=Math.clamp(targetGrowth,targetIsMaiden?FormIds.MAIDEN_MIN_GROWTH:FormIds.DRAGON_MIN_GROWTH,
      targetIsMaiden?FormIds.MAIDEN_MAX_GROWTH:FormIds.DRAGON_MAX_GROWTH);
  String stageArg=FormIds.stage(target,targetGrowth);
  String prevSpecies=species(p);String prevStage=stage;String prevBody=bodyIdFor(p,prevSpecies);
  long mzT1=System.nanoTime();
  runFormCommand(p,target,stageArg);
  long mzT2=System.nanoTime();
  if(!species(p).equals(target)){
   Diag.warn("[SWITCH] 切换失败 target="+target+" stage="+stageArg+" 当前="+species(p));
   runFormCommand(p,target,stageArg);
   if(!species(p).equals(target)){
    String now=species(p);
    Diag.warn("[SWITCH] 重试仍失败，当前="+(now.isEmpty()?"人形":now));
    if(now.isEmpty()){
     if(!prevSpecies.isEmpty()){
      command(p,"dragon "+prevSpecies+" "+prevBody+" "+prevStage+" @s");
      DragonStateProvider.getData(p).setGrowth(p,Math.min(growth,300.0));
      Diag.warn("[SWITCH] 已回滚到 "+prevSpecies+" growth="+growth);
     }
    }
    state(p).action="";
    return false;
   }
  }
  if(Math.abs(h.getGrowth()-targetGrowth)>0.01){
   h.setGrowth(p,targetGrowth);h.setDesiredGrowth(p,targetGrowth);
  }
  String destination=species(p);
  magic=MagicData.getData(p);
  // Dragon Survival's command rebuilds the destination skill tree. Restore purchases from that form's existing data.
  var previousAbilities=previousMagic.getCompound("abilities").getCompound(destination);
  BeloongUtilityAbilities.restoreQuestAbility(p,magic,previousAbilities);
  for(var ability:magic.getAbilities().values()){
   if(!(ability.value().upgrade().orElse(null) instanceof ExperiencePointsUpgrade))continue;
   var previous=previousAbilities.getCompound(ability.location().toString());
   if(previous.contains("level",net.minecraft.nbt.Tag.TAG_ANY_NUMERIC))
    ability.setLevel(Math.clamp(previous.getInt("level"),0,ability.getMaxLevel()));
  }
  FinanceThrow.restoreUnlock(p);
  if(saved.contains(destination)){
   var data=magic.serializeNBT(registry);
   data.getCompound("hotbars").put(destination,saved.getCompound(destination).copy());
   magic.deserializeNBT(registry,data);magic.validateHotbar();
  }
  BloodAwakening.refreshHealthBonus(p);
  ArcbladeCycle.finishSuper(p,st);
  if(landingSuper){
   st.superArcStacks=outgoingArcStacks;
   st.superDragonGrowth=targetIsMaiden?growth:targetGrowth;
  }else ArcbladeCycle.reset(p);
  ArcbladeCycle.addCard(p);
  BeloongUtilityAbilities.addCards(p);
  state(p).attackArcMultiplier=1f;
  state(p).guardArcMultiplier=1f;
  MaidenPassives.switched(p);
  PacketDistributor.sendToPlayer(p,new by.dragonsurvivalteam.dragonsurvival.network.magic.SyncMagicData(magic.serializeNBT(registry)));
  // 变身成功：刷新全部技能冷却，并给「刚用掉的这个变身技能」单独上 5 秒（两个方向各算各的）
  st.available.clear();
  if(!st.veinSuper)vein(p,0);cd(p,target.equals(FormIds.MAIDEN)?"maiden":"back_to_dragon",st.empowered?600:100);
  sound(p,"henshin");
  long mzT3=System.nanoTime();
  if(Diag.enabled()) Diag.log("[MZSWITCH] target="+target+" growth="+targetGrowth+" prepare="+((mzT1-mzT0)/1_000_000L)+"ms command="+((mzT2-mzT1)/1_000_000L)+"ms magic="+((mzT3-mzT2)/1_000_000L)+"ms total="+((mzT3-mzT0)/1_000_000L)+"ms");
  return true;
 }

static void push(Entity e,Vec3 v){e.setDeltaMovement(v);e.hurtMarked=true;if(e instanceof ServerPlayer sp)sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(sp));}
 static void release(ServerPlayer p,State s){
  if(s.hold.equals("moonlight_sonata")||s.hold.equals("sunset_slash")){
   String key=s.hold;int held=p.tickCount-s.holdTick;
   if(Diag.enabled()) Diag.log("[MaidenCharge] skill="+key+" heldTicks="+held+" charged="+(held>=20));
   s.holdTick=0;s.hold="";
   start(p,key,held>=20);
   cd(p,key,skills.containsKey(key)?skills.get(key).get("cooldown_ticks").getAsInt():20);
   return;
  }
  if(!s.hold.equals("throw"))return;
  boolean slotThrow=FinanceThrow.enabled(p);
  int slot=p.getInventory().selected;
  if(slotThrow&&!p.isShiftKeyDown()&&!s.throwCancelled
      &&(s.carried!=null||!p.getMainHandItem().isEmpty())&&!FinanceThrow.ready(p,slot)){
   Carry.resumeAi(s.carried);s.carried=null;return;
  }
  if(!p.isShiftKeyDown()&&!s.throwCancelled){
   ItemStack stack=p.getMainHandItem();
   boolean launched=false;
   if(s.carried instanceof LivingEntity held){
    Carry.launched(p,held,ArcbladeCycle.use(p,"throw"));launched=true;
    if(slotThrow)FinanceThrow.startCooldown(p,slot);
   } else if(stack.getItem() instanceof ArrowItem ammo){
    var arrow=ammo.createArrow(p.level(),stack.copyWithCount(1),p,null);
    var arrowData=arrow.saveWithoutId(new net.minecraft.nbt.CompoundTag());
    arrowData.putByte("PierceLevel",(byte)2);arrow.load(arrowData);
    arrow.pickup=net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED;
    arrow.shootFromRotation(p,p.getXRot(),p.getYRot(),0,3.1f*(1+Math.min(1,(p.tickCount-s.holdTick)/24f)),0);
    launched=p.level().addFreshEntity(arrow);
    if(launched){
     float arcMultiplier=ArcbladeCycle.use(p,"throw");
     arrow.setBaseDamage(arrow.getBaseDamage()*Combat.REGULAR_DAMAGE_MULTIPLIER*arcMultiplier);
     ArcbladeCycle.captureThrow(arrow,arcMultiplier);
    }
    if(slotThrow&&launched)FinanceThrow.startCooldown(p,slot);
    if((launched||!slotThrow)&&!p.isCreative())stack.shrink(1);
   } else if(!stack.isEmpty()){
    var ball=new net.minecraft.world.entity.projectile.Snowball(p.level(),p);
    ball.setItem(stack.copyWithCount(1));ball.addTag("mz_throw");if(p.isCreative())ball.addTag("mz_free_throw");ball.addTag(form(p));
    if(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains("anvil"))ball.addTag("mz_heavy");
    ball.getPersistentData().putFloat(DragonDamage.THROW_SNAPSHOT,DragonDamage.thrownItemDamage(p,stack,ball.getTags().contains("mz_heavy")));
    if(p.tickCount-s.holdTick>=num(skills.get("throw"),"charged_after_ticks",8))ball.addTag("mz_charged");
    ball.shootFromRotation(p,p.getXRot(),p.getYRot(),0,throwSpeed(p,s),0);
    launched=p.level().addFreshEntity(ball);
    if(launched)ArcbladeCycle.captureThrow(ball,ArcbladeCycle.use(p,"throw"));
    if(slotThrow&&launched)FinanceThrow.snapshot(ball,p,slot,FinanceThrow.startCooldown(p,slot));
    if((launched||!slotThrow)&&!p.isCreative())stack.shrink(1);
   }
   if(launched||!slotThrow){
    anim(p,"SpecialSkill_Through");
    if(!slotThrow)cd(p,"throw",skills.get("throw").get("cooldown_ticks").getAsInt());
    sound(p,"minecraft:entity.snowball.throw");
   }
  }Carry.resumeAi(s.carried);s.carried=null;
 }
 static JsonObject ballistics(){var cfg=skills.get("throw");return cfg!=null&&cfg.has("ballistics")?cfg.getAsJsonObject("ballistics"):new JsonObject();}
 static double grabRange(ServerPlayer p){
  var cfg=skills.get("throw");var g=cfg!=null&&cfg.has("grab")?cfg.getAsJsonObject("grab"):new JsonObject();
  double lo=num(g,"range_base",3.0),hi=num(g,"range_max",6.0);
  double growth=0;try{growth=DragonStateProvider.getData(p).getGrowth();}catch(Throwable t){}
  growth=Math.max(0.0,Math.min(1.0,growth));
  return lo+(hi-lo)*growth;
 }
 static double[] creatureThrow(){
  var cfg=skills.get("throw");var c=cfg!=null&&cfg.has("creature")?cfg.getAsJsonObject("creature"):new JsonObject();
  return new double[]{num(c,"speed",2.6),num(c,"speed_heavy",1.7),num(c,"lift",0.30)};
 }
 static float throwSpeed(ServerPlayer p,State s){
  var bl=ballistics();float base=(float)num(bl,"speed_base",1.5),mult=(float)num(bl,"speed_charged_multiplier",2.0);
  float full=(float)Math.max(1,num(bl,"charge_ticks_full",24));float charge=Math.min(1,(p.tickCount-s.holdTick)/full);
  String id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).getPath();
  return id.contains("anvil")?(float)num(bl,"heavy_speed",0.85):base*(1+(mult-1)*charge);
 }
 static com.google.gson.JsonObject bladeFxRules=null;
 static void bladeFx(ServerPlayer p,State s,int ord){
  if(bladeFxRules==null){try(var r2=Malzeno.class.getResourceAsStream("/data/malzeno/combat/skills.json")){bladeFxRules=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(r2,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("blade_fx");}catch(Throwable t){}}
  if(Diag.enabled()) Diag.log("[MZFX-IN] "+s.action+" form="+s.form+" ord="+ord);
  try{
   var fx=bladeFxRules;if(fx==null)return;
   String kind=null,bone=null;
   for(var e:fx.getAsJsonArray("rules")){var r=e.getAsJsonObject();
    if(!r.get("skill").getAsString().equals(s.action))continue;
    String f=r.get("form").getAsString();if(!f.equals("*")&&!f.equals(s.form))continue;
    var hs=r.getAsJsonObject("hits");String k=String.valueOf(ord);
    if(!hs.has(k))continue;
    kind=hs.get(k).getAsString();bone=r.get("bone").getAsString();break;}
   if(kind==null)return;
   String fname=s.form.replace("blood_erosion","blooderosion");String art=kind.equals("slash")?"thrust":kind;String name="mz_"+art+"_"+fname;
   var bones=fx.getAsJsonObject("bones");String boneName=bones.has(bone)?bones.get(bone).getAsString():bone;
   Vec3 look=p.getLookAngle();Vec3 base=p.getEyePosition().add(look.scale(2.0)).add(0,-0.35,0);
   Vec3 right=new Vec3(Math.cos(Math.toRadians(p.getYRot())),0,Math.sin(Math.toRadians(p.getYRot())));
   Vec3 pos=base;
   if(boneName.startsWith("wing_left"))pos=pos.add(right.scale(kind.equals("slash")?-0.1:-0.6));
   else if(boneName.startsWith("wing_right"))pos=pos.add(right.scale(kind.equals("slash")?0.1:0.6));
   else if(boneName.startsWith("tail"))pos=base.subtract(look.scale(1.2));
   if(s.action.equals("ripper_lance"))if(Diag.enabled()) Diag.log("[MZFX-LANCE] ord="+ord+" kind="+kind+" bone="+boneName+" tex="+name);
   if(Diag.enabled()) Diag.log("[MZFX] "+s.action+" form="+s.form+" ord="+ord+" tex="+name);
   if(kind.equals("thrust")){BoneFx.send(p,name,"BreathSource",45f);BoneFx.send(p,name,"BreathSource",-45f);}
   else BoneFx.send(p,name,"BreathSource",0f);
  }catch(Throwable t){}
 }
  static int branchCast(ServerPlayer p,String side,String action){
  if(HiddenUltimate.locked(p))return 0;
  if(!Set.of("left","right").contains(side)||!species(p).equals(FormIds.PRIMORDIAL))return 0;
  String ready=casting(p);boolean left=side.equals("left");
  String key=switch(ready){case "malzeno:blade"->left?"heart_stab":"hagun_slash";case "malzeno:shield"->left?"ruin_burst":"ripper_lance";default->"";};
  if(key.isEmpty())return 0;
  State s=state(p);
  if(action.equals("press")){
   if(!s.action.isEmpty()||p.level().getGameTime()<s.available.getOrDefault(ready,0L))return 0;
   s.chargingBranch=ready.endsWith("blade")?"blade":"shield";s.branchSide=side;
   if(s.branchChargeStart==0)s.branchChargeStart=p.tickCount;
   msg(p,"hold");return 1;
  }
  if(action.equals("cancel")){clearBranchCharge(s);return 1;}
  if(!s.action.isEmpty()||p.level().getGameTime()<s.available.getOrDefault(ready,0L))return 0;
  if(ready.endsWith("shield")&&DragonStateProvider.getData(p).stageId().getPath().equals("newborn"))return 0;
  boolean charged=action.equals("stop")&&form(p).equals("amala")
    &&ready.equals("malzeno:"+s.chargingBranch)&&p.tickCount-s.branchChargeStart>=chargeTicks();
  if(Diag.enabled()) Diag.log("[MZBRANCH] ready="+ready+" side="+side+" action="+action+" held="+(p.tickCount-s.branchChargeStart)+" charged="+charged);
  clearBranchCharge(s);
  MagicData.getData(p).stopCasting(p);cd(p,ready,skills.get(key).get("cooldown_ticks").getAsInt());start(p,key,charged);return 1;
 }
 static void endDash(State s){s.dashSkill="";s.dashRemaining=0;s.dashInvuln=false;s.dashUntil=0;s.dashHits.clear();}
  static void beginDash(ServerPlayer p,State s,String skill,double speed,double dist,float damage,boolean invuln){
   s.dashSkill=skill;s.dashDir=p.getLookAngle().normalize();s.dashSpeed=speed;s.dashRemaining=dist;
   s.dashArcMultiplier=skill.equals(s.action)?s.attackArcMultiplier:1f;
   s.dashDamage=damage*s.dashArcMultiplier;
   s.dashInvuln=invuln;
   s.dashUntil=p.level().getGameTime()+(long)(Math.ceil(dist/Math.max(0.01,speed))+40);s.dashPrev=p.position();s.dashHits.clear();
   if(Diag.enabled()) Diag.log("[MZDASH] begin skill="+skill+" dist="+dist+" speed="+speed+" chargedDamage="+damage);
   push(p,s.dashDir.scale(Math.min(speed,dist)));
  }
  static double segDist(Vec3 a,Vec3 b,Vec3 q){Vec3 ab=b.subtract(a);double len=ab.lengthSqr();double t=len<1e-9?0:Math.clamp(q.subtract(a).dot(ab)/len,0,1);return q.distanceTo(a.add(ab.scale(t)));}
  static void sweepDash(ServerPlayer p,State s,Vec3 from,Vec3 to){
   var union=new net.minecraft.world.phys.AABB(from,to).inflate(2.0);
   for(var t:p.level().getEntitiesOfClass(LivingEntity.class,union,x->Combat.hostile(p,x))){
    if(s.dashHits.contains(t.getUUID()))continue;
    if(segDist(from,to,t.getBoundingBox().getCenter())>1.0+t.getBbWidth())continue;
    if(Combat.dealResolved(p,t,s.dashDamage,s.dashSkill,s.castStart,s.dashArcMultiplier))s.dashHits.add(t.getUUID());
    else s.dashHits.add(t.getUUID());
   }
  }
  static void advanceDash(ServerPlayer p,State s){
   if(s.dashSkill.isEmpty())return;
   if(!s.action.equals(s.dashSkill)||p.level().getGameTime()>s.dashUntil){endDash(s);return;}
   Vec3 from=s.dashPrev,to=p.position();sweepDash(p,s,from,to);
   double moved=Math.hypot(to.x-from.x,to.z-from.z);
   s.dashRemaining-=Math.max(0,moved);s.dashPrev=to;
   if(s.dashRemaining<=0.05){if(Diag.enabled()) Diag.log("[MZDASH] done skill="+s.dashSkill);endDash(s);return;}
   double step=Math.min(s.dashSpeed,s.dashRemaining);
   push(p,s.dashDir.scale(step));
  }
  static boolean sphereTouches(Vec3 center,double r,net.minecraft.world.phys.AABB box){
   double x=Math.clamp(center.x,box.minX,box.maxX),y=Math.clamp(center.y,box.minY,box.maxY),z=Math.clamp(center.z,box.minZ,box.maxZ);
   return center.distanceToSqr(x,y,z)<=r*r;
  }
 static void window(ServerPlayer p,State s,int i,JsonObject w){
  window(p,s,i,w,s.attackArcMultiplier);
 }
 static void window(ServerPlayer p,State s,int i,JsonObject w,float arcMultiplier){
  String action=i<0?"mirror_stance":s.action;
  String skillForm=i<0?form(p):s.form;
  long castId=i<0?p.level().getGameTime():s.castStart;
  var shape=w.getAsJsonObject("shape");String type=shape.get("type").getAsString();double scale=Math.max(Math.clamp(.5+DragonStateProvider.getData(p).getGrowth()/100,.65,2.6),
    Math.clamp(p.getBbHeight()/2.4,.65,2.6));
  double radius=num(shape,"radius",3.0)*scale,length=num(shape,"length",6)*scale,width=num(shape,"width",radius*2/scale)*scale,height=num(shape,"height",4)*scale;
   boolean chargedStab=s.charged&&skillForm.equals("amala")&&action.equals("heart_stab");
   if(chargedStab){radius*=1.35;length*=1.35;width*=1.35;height*=1.35;}
   boolean flashSlash=action.equals("flash_strike")&&"slash".equals(s.flashPhase)&&!skillForm.equals("normal");
   double referenceRange=skillRange(p,action,i);
   boolean rangeLimited=hasReferenceRange(action);
   boolean lanceWing=action.equals("ripper_lance")&&i==0;
   Vec3 flashCenter=p.getBoundingBox().getCenter();
   boolean groundBurst=action.equals("ruin_burst")&&i==0;
   Vec3 burstFwd=Vec3.directionFromRotation(0,p.getYRot());
   double burstLength=rangeLimited?referenceRange:Math.max(7.0,num(shape,"length",7));
   net.minecraft.world.phys.AABB groundBox=null;
   if(groundBurst){
    Vec3 foot=p.position(),tip=foot.add(burstFwd.scale(burstLength));
    double gx0=Math.min(foot.x,tip.x)-1.8,gx1=Math.max(foot.x,tip.x)+1.8;
    double gz0=Math.min(foot.z,tip.z)-1.8,gz1=Math.max(foot.z,tip.z)+1.8;
    double top=p.getY()+Math.max(4.0,p.getBbHeight()+1.0);
    groundBox=new net.minecraft.world.phys.AABB(gx0,foot.y-1.0,gz0,gx1,top,gz1);
   }
  Vec3 look=p.getLookAngle(),right=new Vec3(Math.cos(Math.toRadians(p.getYRot())),0,Math.sin(Math.toRadians(p.getYRot()))),up=right.cross(look).normalize(),origin=p.getEyePosition();boolean first=s.hits.computeIfAbsent(i,k->new HashSet<>()).isEmpty();
  if(i>=0&&w.has("damage")&&s.fxWindow!=i&&!flashSlash){s.fxWindow=i;s.fxOrdinal++;bladeFx(p,s,s.fxOrdinal);}
   double reach=flashSlash?referenceRange+2:groundBurst?burstLength+3:rangeLimited?referenceRange+2:Math.max(radius,length)+width;
   for(var target:p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(reach),l->l!=p&&!p.isAlliedTo(l)&&(!(l instanceof Player other)||p.canHarmPlayer(other)))){
    Vec3 d=target.getBoundingBox().getCenter().subtract(origin);double f=d.dot(look),pad=target.getBbWidth()*.5;
    if(flashSlash){
     if(!sphereTouches(flashCenter,referenceRange,target.getBoundingBox()))continue;
    }else if(groundBurst){
     if(!groundBox.intersects(target.getBoundingBox()))continue;
     if(d.length()>referenceRange+pad)continue;
    }else{
   if(type.equals("sphere")?d.length()>radius+pad:(f< -pad&&!lanceWing)||f>length+pad||Math.abs(d.dot(right))>width/2+pad||Math.abs(d.dot(up))>height/2+target.getBbHeight()/2)continue;
   if(type.equals("cylinder")&&Math.hypot(d.dot(right),d.dot(up))>radius+pad)continue;
   if(action.equals("ruin_burst")&&i==0&&f< -pad)continue;
   if(rangeLimited&&d.length()>referenceRange+pad&&!(lanceWing&&lanceBackCover(p,target,referenceRange)))continue;
   if(!type.equals("cylinder")&&!p.hasLineOfSight(target))continue;
    }
   if(!s.hits.get(i).add(target.getUUID()))continue;
   
   boolean blood=skillForm.equals("blood_erosion"),moon=skillForm.equals("amala");
   float damage=windowDamage(p,s,w)*arcMultiplier;
   if(action.equals("flash_strike")&&blood&&Passives.infected(target)){damage*=1.25f;}
   float healthBefore=target.getHealth();
   boolean targetHadBlood=Passives.infected(target);
   if(!Combat.dealResolved(p,target,damage,action,castId,arcMultiplier))continue;
   float healthDamage=Math.max(0,healthBefore-target.getHealth());
    if(action.equals("ripper_lance")&&skillForm.equals("blood_erosion")&&i==2){
     if(s.hits.get(i).size()==1){String[] pool={"hookslash","hookslash1","hookslash2","wetslash1","wetslash2","wetslash3"};sound(p,pool[p.getRandom().nextInt(pool.length)]);}
     Vec3 pull=p.position().subtract(target.position());
     if(pull.length()>0.1)push(target,pull.normalize().scale(0.45).add(0,0.15,0));
     if(Diag.enabled()) Diag.log("[MZ360] entity="+target.getId()+" dmg="+damage);
    }
   if(first&&i!=2){String[] pool={"hookslash","hookslash1","hookslash2","wetslash1","wetslash2","wetslash3"};sound(p,pool[p.getRandom().nextInt(pool.length)]);first=false;}
   if(blood&&(action.equals("heart_stab")||action.equals("hagun_slash"))&&targetHadBlood){
    var hv=variant(action,skillForm);
    if(hv.has("heal")){var h=hv.getAsJsonObject("heal");float per=(float)num(h,"per_enemy",2),cap=(float)num(h,"cap",10);
     if(s.healed<cap){float give=Math.min(per,cap-s.healed);s.healed+=give;p.heal(give);}}
   }
   if(blood&&action.equals("flash_strike"))Passives.consumeInfection(target);
   if(healthDamage>0&&!s.aggressive&&skillForm.equals("normal")&&species(p).equals(FormIds.PRIMORDIAL)){
    float healing=healthDamage*.15f;
    float extra=Math.max(0,p.getHealth()+healing-p.getMaxHealth());
    p.heal(healing);
    if(extra>0&&p.getAbsorptionAmount()<p.getMaxHealth()*.1f)
     grantAbsorption(p,Math.min(extra,p.getMaxHealth()*.1f-p.getAbsorptionAmount()));
   }
    if(groundBurst&&s.charged){
     if(s.launched.add(target.getUUID())&&target.isAlive()
       &&Carry.dealCreatureThrowHit(p,target,target,castId,arcMultiplier)&&target.isAlive())
      Carry.launched(p,target,arcMultiplier);
    }else if(action.equals("ruin_burst")||action.equals("flash_strike"))
     push(target,moon?new Vec3(0,.95,0):look.scale(.85).add(0,.25,0));
   if(moon&&action.equals("ruin_burst")){p.getPersistentData().putLong("mz_guard_buff",p.level().getGameTime()+600);p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,600,1));}
   if(moon&&action.equals("flash_strike")&&s.launched.add(target.getUUID())){
    if(s.launched.size()==1){s.transmitted=p.getActiveEffects().stream().filter(e->e.getEffect().value().getCategory()==MobEffectCategory.HARMFUL).map(MobEffectInstance::new).toList();for(var effect:s.transmitted)p.removeEffect(effect.getEffect());}
    for(var effect:s.transmitted)target.addEffect(new MobEffectInstance(effect));
    if(target.getActiveEffects().stream().anyMatch(e->e.getEffect().value().getCategory()==MobEffectCategory.HARMFUL)){push(target,new Vec3(0,1.35,0));target.getPersistentData().putLong("mz_hard_landing",p.level().getGameTime()+100);}
    grantAbsorption(p,3);
   }
   if(moon&&action.equals("ripper_lance")&&i==1){
    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,60,8));
    target.getPersistentData().putLong("mz_stunned",p.level().getGameTime()+60);
    if(target instanceof Mob mob){mob.setTarget(null);mob.getNavigation().stop();}
   }
   if(moon&&action.equals("heart_stab")){
    target.addEffect(new MobEffectInstance(Assets.ARMOR_BREAK,300,0,false,true));
    long due=p.level().getGameTime()+4;
    if(chargedStab){
     if(s.chargedEcho.add(target.getUUID())){
      float echo=DragonDamage.amount(p,"heart_stab")*.16f*arcMultiplier;
      s.delayed.add(new State.Echo(target.getUUID(),echo,due,action,castId,arcMultiplier,false));
      s.delayed.add(new State.Echo(target.getUUID(),echo,due+4,action,castId,arcMultiplier,false));
     }
    }else s.delayed.add(new State.Echo(target.getUUID(),damage*.5f,due,action,castId,arcMultiplier,true));
   }
  }
 }
 static float windowDamage(ServerPlayer p,State s,JsonObject w){
  if(w.has("damage_reference"))return DragonDamage.referenceAmount(p,w,false);
  if(s.action.equals("sunset_slash"))return DragonDamage.referenceAmount(p,variant(s.action,s.form),false);
  float aggression=s.aggressive&&s.form.equals("normal")&&species(p).equals(FormIds.PRIMORDIAL)?1.15f:1f;
  if(!w.has("damage_share"))return (float)num(w,"damage",6)*damageScale(p)*aggression;
  var profile=variant(s.action,s.form);
  String curve=profile.has("damage_curve")?profile.get("damage_curve").getAsString():s.action;
  double share=s.charged?num(w,"charged_damage_share",num(w,"damage_share",1)):num(w,"damage_share",1);
  return DragonDamage.amount(p,curve)*(float)share*aggression;
 }
 static final ResourceLocation ABSORPTION_LIMIT=ResourceLocation.parse("malzeno:temporary_hearts");
 static void grantAbsorption(ServerPlayer p,float extra){
  var attribute=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION);
  if(extra<=0||attribute==null)return;
  float amount=p.getAbsorptionAmount()+extra;
  attribute.removeModifier(ABSORPTION_LIMIT);
  double required=amount-attribute.getValue();
  if(required>0)attribute.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(ABSORPTION_LIMIT,required,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
  p.setAbsorptionAmount(amount);
 }
 static double num(JsonObject o,String k,double d){return o.has(k)?o.get(k).getAsDouble():d;}
 private static final List<String> DRAGON_SLOTS=List.of("blade","shield","flash_strike","power_release");
 private static void initializeDragonSlots(ServerPlayer p){
  var persistent=p.getPersistentData();
  if(persistent.getBoolean("mz_dragon_slots_v1") || !species(p).equals(FormIds.PRIMORDIAL))return;
  var magic=MagicData.getData(p);
  var keys=DRAGON_SLOTS.stream().map(name->magic.getAbilities().keySet().stream()
      .filter(key->key.location().equals(ResourceLocation.fromNamespaceAndPath("malzeno",name)))
      .findFirst()).toList();
  if(keys.stream().anyMatch(Optional::isEmpty))return;
  for(int i=0;i<4;i++){
   if(magic.fromSlot(i)!=null){persistent.putBoolean("mz_dragon_slots_v1",true);return;}
  }
  for(int i=0;i<4;i++)magic.moveAbilityToSlot(keys.get(i).orElseThrow(),i);
  var data=magic.serializeNBT(p.registryAccess());
  var saved=persistent.getCompound("mz_form_slots");
  saved.put(species(p),data.getCompound("hotbars").getCompound(species(p)).copy());
  persistent.put("mz_form_slots",saved);
  persistent.putBoolean("mz_dragon_slots_v1",true);
  PacketDistributor.sendToPlayer(p,new by.dragonsurvivalteam.dragonsurvival.network.magic.SyncMagicData(data));
 }
 public void sizeLog(PlayerTickEvent.Post e){
  if(!Diag.enabled())return;
  if(!(e.getEntity() instanceof ServerPlayer p))return;
  if(p.tickCount%100!=0||!FormIds.owns(species(p)))return;
  var hh=DragonStateProvider.getData(p);
  if(Diag.enabled()) Diag.log("[MZSIZE] species="+hh.speciesId()+" growth="+hh.getGrowth()+" stage="+hh.stageId()+" scale="+p.getScale()+" height="+p.getBbHeight());
 }
 void tick(PlayerTickEvent.Post e){
  if(e.getEntity() instanceof ServerPlayer sp&&FormIds.owns(species(sp))){State st=state(sp);if(st.empowered&&!st.holdEmpower&&form(sp).equals("normal")){st.empowered=false;vein(sp,0);}}
  if(e.getEntity() instanceof ServerPlayer p&&p.tickCount%10==0)FinanceThrow.ensureSkill(p);
  if(!(e.getEntity() instanceof ServerPlayer p))return;
  if(FormIds.isMaiden(p))clampMaidenGrowth(p);
  BloodAwakening.refreshHealthBonus(p);
  Passives.clearControl(p);
  Passives.updateSelfBloodblight(p);
  MaidenPassives.clearAnimalFear(p);
  ArcbladeCycle.tick(p);reach(p);if(p.tickCount%10==0)initializeDragonSlots(p);if(p.tickCount%40==0&&FormIds.owns(species(p)))syncHud(p);SignDelivery.cleanup(p,false);if(FormIds.owns(species(p))&&MagicData.getData(p).getCurrentMana()>0)MagicData.getData(p).setCurrentMana(p,0);if(p.tickCount%20==0&&FormIds.owns(species(p)))PacketDistributor.sendToPlayer(p,new VisualSync(p.getId(),"",p.level().getGameTime(),bal(p)));State s=p.getPersistentData().contains("mz_transform_end")||BranchReady.supports(casting(p))?state(p):states.get(p);
  if(p.getPersistentData().contains(SAVED_GRAVITY)&&(s==null||(!s.flashHover&&s.superLift==0&&!s.action.equals("power_release")&&!HiddenUltimate.locked(p))))restoreSkillGravity(p);
  if(s==null)return;
  HiddenUltimate.tick(p);
  updateGunAnim(p,s);
  if(FormIds.isMaiden(p))killFlight(p);
  String currentSpecies=species(p);
  if(!p.isAlive()||!FormIds.owns(currentSpecies)||(s.dim!=null&&s.dim!=p.level().dimension())){if(!s.sentReady.isEmpty())PacketDistributor.sendToPlayer(p,new BranchReady(""));restoreSkillGravity(p);ArcbladeCycle.finishSuper(p,s);states.remove(p);return;}BranchReady.sync(p,s);s.dim=p.level().dimension();long now=p.level().getGameTime();
  if(!(s.veinSuper&&(s.action.equals("landing_girl")&&FormIds.MAIDEN.equals(currentSpecies)
    ||s.action.equals("landing_dragon")&&FormIds.PRIMORDIAL.equals(currentSpecies))))ArcbladeCycle.finishSuper(p,s);
  if(s.hold.equals("mirror_stance")&&s.guardLatch&&s.guardUntil>0&&p.tickCount>=s.guardUntil&&casting(p).equals("malzeno:mirror_stance"))MagicData.getData(p).stopCasting(p);
  if((s.hold.equals("moonlight_sonata")||s.hold.equals("sunset_slash"))&&s.action.isEmpty()&&s.holdTick>0){
   int held=Math.min(20,p.tickCount-s.holdTick);int pct=held*5;
   if(p.tickCount%2==0)msg(p,pct>=100?"charged":"charging",pct+"%");
  }
  if(!s.hold.isEmpty()&&!casting(p).equals("malzeno:"+s.hold)&&now>s.lastHold){release(p,s);
   if(s.hold.equals("blade")||s.hold.equals("shield"))clearBranchCharge(s);
   if(s.hold.equals("mirror_stance")&&s.guardUntil>p.tickCount){if(p.tickCount-s.guardStart<=4){s.guardUntil=s.guardStart+guardTicks("tap_seconds");anim(p,"Skill4_ViciousBarbs_block");}else s.guardUntil=0;}
   s.hold="";s.guardLatch=false;s.shieldPose="";}
  if(s.hold.equals("throw")&&s.carried==null&&!p.getMainHandItem().isEmpty()){
   var bl=ballistics();float full=(float)Math.max(1,num(bl,"charge_ticks_full",20));
   int charged=(int)Math.min(full,p.tickCount-s.holdTick);int pct=(int)(100f*charged/full);
   if(p.tickCount%2==0)msg(p,pct>=100?"charged":"charging",pct+"%");
  }
  if(s.carried!=null&&(!s.carried.isAlive()||s.carried.level()!=p.level()||s.carried.isRemoved())){Carry.resumeAi(s.carried);s.carried=null;}
  if(s.carried instanceof ServerPlayer held&&(held.isSpectator()||held.isCreative()||!p.canHarmPlayer(held))){Carry.resumeAi(s.carried);s.carried=null;}
  if(s.carried!=null&&s.carried.isAlive()&&s.carried.level()==p.level()){Vec3 v=p.getEyePosition().add(p.getLookAngle().scale(2));v=v.subtract(0,.6,0);if(p.level().noCollision(s.carried,s.carried.getBoundingBox().move(v.subtract(s.carried.position())))){s.carried.teleportTo(v.x,v.y,v.z);s.carried.fallDistance=0;}}
  if(p.getAbsorptionAmount()<=0){var attribute=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION);if(attribute!=null&&attribute.hasModifier(ABSORPTION_LIMIT))attribute.removeModifier(ABSORPTION_LIMIT);}
  if(s.transformEnd>0&&now<s.transformEnd&&bal(p)!=0){var empowered=bal(p)<0?Assets.BLOOD:Assets.AMALA;if(!p.hasEffect(empowered))p.addEffect(new MobEffectInstance(empowered,(int)(s.transformEnd-now),0,false,false));}
  if(s.transformEnd>0&&(now>=s.transformEnd||now%20==0)){int n=bal(p);int remaining=(int)Math.clamp((s.transformEnd-now+19)/20,0,100);bal(p,Integer.signum(n)*Math.min(Math.abs(n),remaining));if(now>=s.transformEnd||bal(p)==0){s.transformEnd=0;p.getPersistentData().remove("mz_transform_end");bal(p,0);p.removeEffect(Assets.BLOOD);p.removeEffect(Assets.AMALA);}else if(n>0){p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,42));p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,42));}else p.setHealth(Math.max(1,p.getHealth()-.02f*p.getMaxHealth()));}
  if(s.superLift!=0&&!s.action.equals("landing_dragon"))dropEntity(p);
  if(s.invulnUntil>0&&p.level().getGameTime()>=s.invulnUntil){s.invulnUntil=0;p.setInvulnerable(false);}
  s.waves.removeIf(w->w.advance(p));s.delayed.removeIf(hit->{
   if(now<hit.due())return false;
   if(p.serverLevel().getEntity(hit.target()) instanceof LivingEntity t&&Combat.hostile(p,t)
     &&Combat.dealResolved(p,t,hit.amount(),hit.action(),hit.castId(),hit.arcMultiplier())&&hit.reward())
     chargeVein(p,"echo:"+hit.target()+":"+hit.due());
   return true;});
  if(!s.dashSkill.isEmpty())advanceDash(p,s);
  if(!form(p).equals("amala")&&!s.chargingBranch.isEmpty())clearBranchCharge(s);
  if(s.action.isEmpty())return;int age=s.age++;String key=s.action;
  if(key.equals("flash_strike")&&"move".equals(s.flashPhase)){
   if(age==0)anim(p,"Skill3_FlashStrike_move");
   if(age>=12){
    if(s.flashTarget!=null)moveTo(p,s.flashTarget);
    if(s.form.equals("normal")){s.action="";s.flashPhase="";}
    else{
     p.teleportTo(p.getX(),p.getY()+5,p.getZ());
     grantInvuln(p,3);beginSkillHover(p);s.flashHover=true;
     anim(p,s.form.equals("amala")?"Skill3_FlashStrike_CrossSlash_Amala":"Skill3_FlashStrike_CrossSlash_Blooderosion");
     s.flashPhase="slash";s.age=0;s.hits.clear();s.fxWindow=-1;s.fxOrdinal=0;
     if(Diag.enabled()) Diag.log("[MZFLASH] slash start form="+s.form);
    }
   }
   return;
  }
  if(key.equals("power_release")){
   if(age==10){
    anim(p,"Skill4_Henshin");
    Vec3 chest=p.position().add(0,p.getEyeHeight()*0.85,0);
    // 用普通粒子类型，施法者 id 通过 vx 传过去（自定义 ParticleType 的 provider 没挂上）
    bothParticles(p,chest,0);
   }
   if(age>=12&&age<=40&&age%2==0)Vfx.stream(p);
   if(age>=55){terror(p);boolean bl=s.form.equals("blood_erosion");p.removeEffect(Assets.BLOOD);p.removeEffect(Assets.AMALA);p.addEffect(new net.minecraft.world.effect.MobEffectInstance(bl?Assets.BLOOD:Assets.AMALA,4000,0,false,false,true));bal(p,bl?-100:100);vein(p,0);s.empowered=true;s.superForm="";syncHud(p);s.transformEnd=now+2000;p.getPersistentData().putLong("mz_transform_end",s.transformEnd);for(var mob:p.level().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(8),m->Combat.hostile(p,m)&&m.getRandom().nextFloat()<.5f)){mob.addEffect(new MobEffectInstance(Assets.FEAR,100,0,false,true,true));mob.getPersistentData().putLong("mz_fear",now+100);mob.setTarget(null);Vec3 away=mob.position().subtract(p.position()).normalize().scale(5).add(mob.position());mob.getNavigation().moveTo(away.x,away.y,away.z,1.35);}p.removeEffect(Assets.BLOOD);p.removeEffect(Assets.AMALA);p.addEffect(new MobEffectInstance(bal(p)<0?Assets.BLOOD:Assets.AMALA,2000,0,false,false));s.action="";}return;}
  // 龙 → 龙娘：Skill6_Henshin_To_GirlState(1.0s/20t) 播完再切，切完立刻随机落地动作
  if(key.equals("maiden")){
   if(age==0)anim(p,"Skill6_Henshin_To_GirlState");
   if(age>=20){if(switchForm(p,FormIds.MAIDEN)){s.action="landing_girl";s.age=0;}else s.action="";}
   return;
  }
  if(key.equals("landing_girl")){
   boolean sup=s.veinSuper;
   if(age==0){
    anim(p,sup?EMP_LANDING_GIRL:(p.getRandom().nextBoolean()?"Skill1_SuperHeroLanding1":"Skill1_SuperHeroLanding2"));
    sound(p,"landing_girl");
    if(sup)sound(p,"terry_sa2");
   }
   if(sup){
    if(age==0)s.superForm=s.form;
    // 创生之柱：三段能量喷泉 0.29s / 1.04s / 1.96s，手部十字闪 1.38-1.75s
    
    int arcStacks=s.superArcStacks;
    float arcMultiplier=ArcbladeCycle.damageMultiplier(arcStacks);
    float amount=DragonDamage.amount(s.superDragonGrowth,"genesis")*ArcbladeCycle.superMultiplier(arcStacks);
    if(age==6||age==21){area(p,6.0,amount*(22f/72f),true,arcMultiplier);Vfx.geyser(p,age,12f);}
    if(age==39){
     try{area(p,7.5,amount*(28f/72f),true,arcMultiplier);}
     finally{ArcbladeCycle.finishSuper(p,s);}
     Vfx.geyser(p,age,18f);vein(p,Math.max(0,vein(p)-6));
    }
    if(age==27)Vfx.dark(p,8);
    if(age==28)Vfx.cross(p,8);
    if(age==40)Vfx.clearDark(p);
    if(age>=53){s.action="";s.veinSuper=false;s.holdEmpower=false;s.superForm="";if(s.testSuper)clearTestSuper(p);}
   }else{
    if(age==6){
     Area(p,5.0,10f,true);
     Assets.particle(p,"landing_girl",p.position(),Vec3.ZERO);
     sound(p,"boom");
    }
    if(age>=40){s.action="";}
   }
   return;
  }
  // 龙娘 → 龙：Skill1_BackToDragon(1.0s/20t) 播完再切，切完立刻落地
  if(key.equals("sunset_slash")&&s.charged&&age==6){
    beginDash(p,s,"sunset_slash",1.25,5,DragonDamage.referenceAmount(p,variant(key,s.form),true),false);
   Vec3 origin=p.getEyePosition();
   Assets.particle(p,"sunset_slash",origin.add(p.getLookAngle().scale(3.0)),Vec3.ZERO);
   sound(p,"minecraft:entity.player.attack.sweep");
  }

  if(key.equals("back_to_dragon")){
   if(age==0)anim(p,"Skill1_BackToDragon");
   if(age>=20){if(switchForm(p,FormIds.PRIMORDIAL)){s.action="landing_dragon";s.age=0;}else s.action="";}
   return;
  }
  if(key.equals("landing_dragon")){
   boolean sup=s.veinSuper;
   if(age==0)anim(p,sup?EMP_LANDING_DRAGON:"Skill6_Henshin_Super_Herald_Landing");
   if(sup){
    if(age==0)s.superForm=s.form;
    // 灭亡之歌：音爆入场 0-0.13s，蓄力 0.13-1.17s，冲击帧 1.17-1.25s，核爆 1.25s
    if(age==1){sound(p,"sa3_explose");Vfx.sonic(p);Vfx.dark(p,45);Vfx.camera(p,true);liftEntity(p,6.875);}
    if(age==3){Vec3 chest=p.position().add(0,p.getEyeHeight()*0.85,0);bothParticles(p,chest,0);}
    if(age>=3&&age<=23&&age%2==0)Vfx.stream(p);
    if(age>=3&&age<=23&&age%4==0)Vfx.sparks(p,3);
    if(age==23&&Options.impactFlash(p))Vfx.impact(p);
    if(age==25){
     sound(p,"boom");
     try{nuke(p,s.superArcStacks);}
     finally{ArcbladeCycle.finishSuper(p,s);}
     vein(p,Math.max(0,vein(p)-6));
     int b=bal(p);int nb=Integer.signum(b)*Math.max(0,Math.abs(b)-40);bal(p,nb);
     if(nb==0){s.holdEmpower=true;s.terminatedThisCast=true;}
    }
    if(age>=40&&age<45)descendEntity(p,6.875-(age-39)*(5.625/6.0));
    if(age>=45){dropEntity(p);
     s.action="";s.veinSuper=false;s.superForm="";
     Vfx.clearDark(p);Vfx.camera(p,false);
     if(s.terminatedThisCast||bal(p)==0){s.empowered=false;s.holdEmpower=false;s.terminatedThisCast=false;syncHud(p);}
     if(s.testSuper)clearTestSuper(p);
    }
   }else{
    if(age==7){sound(p,"landing_dragon");Assets.particle(p,"landing_dragon",p.position(),Vec3.ZERO);Area(p,6.5,12f,false);}
    if(age==16){sound(p,"boom");Cone(p,8.1,3.45,12f);}
    if(age>=30){s.action="";}
   }
   return;
  }
  boolean pureLance=key.equals("ripper_lance");
  if(pureLance&&age==0){
   float dash=DragonDamage.amount(p,key)*(float)num(variant(key,s.form),"dash_share",.15)*(s.charged?1.35f:1);
   beginDash(p,s,"ripper_lance",1.0,s.charged?14:10,dash,true);
  }
  if(key.equals("ripper_lance")&&age<20&&!pureLance)push(p,new Vec3(p.getLookAngle().x*.5,p.getDeltaMovement().y,p.getLookAngle().z*.5));
  if(key.equals("moonlight_sonata")&&(age==2||age==9)){
   float damage=DragonDamage.referenceAmount(p,variant(key,s.form),s.charged)/2;
   spawnWave(p,damage,1,s.charged?1.6f:1f);
   sound(p,"minecraft:entity.player.attack.sweep");
  }
  if(key.equals("flash_strike")&&!s.form.equals("normal")&&age==2)push(p,new Vec3(0,-1.4,0));
  JsonObject var=variant(key,s.form);int end=12;
  if(var.has("windows")){int i=0;for(var node:var.getAsJsonArray("windows")){var w=node.getAsJsonObject();int start=w.get("start_tick").getAsInt(),stop=w.get("end_tick").getAsInt();end=Math.max(end,stop+4);
   if(age>=start&&age<=stop&&!key.equals("moonlight_sonata")&&!(key.equals("sunset_slash")&&s.charged)){if(age==start){sound(p,key.equals("ruin_burst")?(i==0?"boom":"minecraft:entity.warden.sonic_boom"):"minecraft:entity.player.attack.sweep");p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK,p.getX(),p.getEyeY(),p.getZ(),1,0,0,0,0);}window(p,s,i,w);
    if(key.equals("hagun_slash")&&i==1&&s.form.equals("amala")&&(age==start||(s.charged&&age==start+3)))
     spawnWave(p,DragonDamage.amount(p,key)*(float)num(var,s.charged?"charged_wave_share":"wave_share",.4),0);
    if(age==start&&key.equals("ruin_burst")&&i==1)Vfx.sonicBeam(p,skillRange(p,key,i));
    if(age==start&&key.equals("sunset_slash")){Vec3 origin=p.getEyePosition();Assets.particle(p,"sunset_slash",origin.add(p.getLookAngle().scale(3.0)),Vec3.ZERO);if(s.charged)moveTo(p,aimPoint(p,5.6).subtract(0,p.getEyeHeight(),0));}
   }
   i++;}}
  if(!p.onGround()&&var.has("movement")&&!(key.equals("ripper_lance")&&s.form.equals("amala")))for(var node:var.getAsJsonArray("movement")){var mo=node.getAsJsonObject();if(age==mo.get("tick").getAsInt()){double right=num(mo,"right",0);if(right!=0){Vec3 r=new Vec3(Math.cos(Math.toRadians(p.getYRot())),0,Math.sin(Math.toRadians(p.getYRot())));push(p,r.scale(right*.33).add(0,p.getDeltaMovement().y,0));}}}
  if(key.equals("flash_strike")&&"slash".equals(s.flashPhase))end=Math.max(end,42);
  if(age>=end)s.action="";if(s.action.isEmpty()&&s.flashHover){restoreSkillGravity(p);s.flashHover=false;}
 }
 void damage(LivingIncomingDamageEvent e){
  if(e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)
    &&e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.Snowball ball
    &&ball.getTags().contains("mz_throw"))e.setAmount(Combat.regularDamage(e.getAmount()*ArcbladeCycle.thrownMultiplier(ball)));
  if(SonicSpinDamage.matches(e.getEntity(),e.getSource().getEntity()))e.setAmount(Combat.regularDamage(e.getAmount()*1.25f));
  if(e.getSource().is(DamageTypesCB.AIR_STRIKE)&&e.getSource().getEntity() instanceof ServerPlayer attacker
    &&FormIds.PRIMORDIAL.equals(species(attacker)))e.setAmount(Combat.regularDamage(e.getAmount()));
  if(e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FALL)&&e.getEntity().getPersistentData().getLong("mz_hard_landing")>e.getEntity().level().getGameTime()){
   e.getEntity().getPersistentData().remove("mz_hard_landing");e.setAmount(Combat.regularDamage(e.getAmount()*1.5f));
  }
  Passives.outgoing(e);
  if(e.getSource().getEntity() instanceof LivingEntity source && source.getPersistentData().getLong("mz_stunned")>source.level().getGameTime()){e.setCanceled(true);return;}
  if(e.getSource().getEntity() instanceof LivingEntity attacker&&attacker.hasEffect(Assets.FEAR))e.setAmount(e.getAmount()*.9f);
  if(!e.getSource().is(DamageTypesCB.BLOODBLIGHT)){
   if(e.getEntity().hasEffect(Assets.FEAR))e.setAmount(e.getAmount()*1.1f);
   if(e.getEntity().hasEffect(Assets.ARMOR_BREAK))e.setAmount(e.getAmount()*1.2f);
  }
  if(!(e.getEntity() instanceof ServerPlayer p)||!FormIds.owns(species(p)))return;State s=state(p);
  if(!s.dashSkill.isEmpty()&&s.dashInvuln&&p.level().getGameTime()<=s.dashUntil){e.setCanceled(true);return;}
  if(p.getPersistentData().getLong("mz_guard_buff")>p.level().getGameTime())e.setAmount(e.getAmount()*.5f);
  Passives.incoming(e,p);if(e.isCanceled())return;
  
  if(e.getSource().is(net.minecraft.world.damagesource.DamageTypes.MAGIC)||e.getSource().is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)||e.getSource().typeHolder().unwrapKey().map(k->k.location().getNamespace().equals("irons_spellbooks")).orElse(false)){double[] magic={3,2.8,2.6,2.4,2.2,2.1};e.setAmount((float)(e.getAmount()*magic[Math.clamp(Options.level(p,"heavenly_tyrant")-1,0,5)]));}
  if(p.tickCount<s.guard){e.setCanceled(true);return;}
  Vec3 src=e.getSource().getSourcePosition();if(src==null||src.subtract(p.position()).dot(p.getLookAngle())<=0)return;
  if(s.carried instanceof LivingEntity living&&living.isAlive()&&e.getSource().getEntity()!=living){s.carried=null;try{living.hurt(e.getSource(),e.getAmount()*(living instanceof net.minecraft.world.entity.animal.IronGolem?.25f:1));}finally{if(living.isAlive())s.carried=living;}if(living instanceof net.minecraft.world.entity.animal.IronGolem iron && living.isAlive())iron.setTarget(p);e.setCanceled(true);return;}
  boolean wingShield=casting(p).equals("malzeno:shield")&&p.level().getGameTime()>=s.available.getOrDefault("malzeno:shield",0L)&&!DragonStateProvider.getData(p).stageId().getPath().equals("newborn");
  if(wingShield){
   var rules=variant("mountain_shield","normal").getAsJsonObject("block");
   double facing=src.subtract(p.getEyePosition()).multiply(1,0,1).normalize().dot(p.getLookAngle().multiply(1,0,1).normalize());
   if(facing<Math.cos(Math.toRadians(num(rules,"angle",120)*.5))||e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD))return;
   if(e.getSource().getDirectEntity() instanceof LivingEntity hitter&&hitter.getMainHandItem().getItem() instanceof AxeItem){
    MagicData.getData(p).stopCasting(p);cd(p,"malzeno:shield",skills.get("mountain_shield").get("cooldown_ticks").getAsInt());s.shieldPose="";
   }
  }
  if(wingShield||species(p).equals(FormIds.MAIDEN)&&p.tickCount<s.guardUntil){
   e.setCanceled(true);if(p.tickCount>=s.available.getOrDefault("blocksound",0L)){sound(p,"block"+(1+p.getRandom().nextInt(3)));s.available.put("blocksound",(long)p.tickCount+20);}
   if(p.tickCount<s.guardUntil){
    Assets.particle(p,"eclipse_hooks",p.getEyePosition().add(p.getLookAngle().scale(2)),Vec3.ZERO);
    s.guardUntil=0;
    s.guard=p.tickCount+guardTicks("invuln_seconds");
    s.available.put("mirror_stance",p.level().getGameTime()+skills.get("mirror_stance").get("cooldown_ticks").getAsInt());
    cutAllCooldowns(p,20);
    if(casting(p).equals("malzeno:mirror_stance"))MagicData.getData(p).stopCasting(p);
    var counter=variant("mirror_stance","normal").getAsJsonObject("counter");
    anim(p,counter.get("animation").getAsString());
    s.hits.remove(-1);
    window(p,s,-1,counter,s.guardArcMultiplier);
    if(s.hits.get(-1).isEmpty())sound(p,"hookslash"+(p.getRandom().nextBoolean()?1:2));
   }
  }
 }
 void ate(LivingEntityUseItemEvent.Finish e){if(e.getEntity() instanceof ServerPlayer p&&FormIds.owns(species(p))&&form(p).equals("normal")&&!state(p).action.equals("power_release")){String id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).toString();if(id.equals("malzeno:bunny_dango")||id.equals("malzeno:inactive_qurio")){bal(p,bal(p)+(id.endsWith("dango")?50:-50));p.displayClientMessage(Component.translatable("malzeno.panel.balance",bal(p)),true);}}}
}
