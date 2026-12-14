package demo;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.common.codecs.Modifier;
import by.dragonsurvivalteam.dragonsurvival.common.codecs.ModifierType;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.AttributeModifierSupplier;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.stage.DragonStage;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Only the active form grows. On switch convert both actual and desired size via elapsed ticks. */
public final class SharedGrowth {
    private static final String MIGRATED = "mz_shared_age_v1";
    private static final ResourceLocation MAIDEN = ResourceLocation.parse(FormIds.MAIDEN);
    private SharedGrowth() {}

    public interface Clock {
        void malzeno$setTimeline(Timeline timeline);
        Timeline malzeno$timeline();
    }

    // Keep DS stage modifier IDs so DS clears these on stage, species and body changes.
    private record Stats(List<Modifier> modifiers) implements AttributeModifierSupplier {
        public ModifierType getModifierType() { return ModifierType.DRAGON_STAGE; }
    }

    public static final class Timeline {
        private final List<Holder.Reference<DragonStage>> stages;
        private final List<Stats> stats;
        private final NativeBalance.Curve curve;
        public Timeline(RegistryAccess registry) {
            stages = registry.registryOrThrow(DragonStage.REGISTRY).holders()
                .filter(h -> h.value().isDefault())
                .sorted(Comparator.comparingDouble(h -> h.value().growthRange().min())).toList();
            curve = new NativeBalance.Curve(stages.stream().map(Holder::value)
                .map(s -> new NativeBalance.Stage(s.growthRange().min(),s.growthRange().max(),s.ticksUntilGrown()))
                .toArray(NativeBalance.Stage[]::new));
            stats = stages.stream().map(h -> new Stats(h.value().modifiers().stream()
                .filter(m -> m.attribute().equals(Attributes.MAX_HEALTH) || m.attribute().equals(Attributes.ATTACK_DAMAGE))
                .toList())).toList();
        }
        public int duration() { return curve.total; }
        private int index(double growth) {
            for (int i=0;i<stages.size()-1;i++)
                if (growth < stages.get(i).value().growthRange().max()) return i;
            return stages.size()-1;
        }
        public Holder<DragonStage> itemStage(double desired) {
            return stages.get(index(curve.toDragon(desired)));
        }
        public void applyStats(LivingEntity entity, double maidenGrowth) {
            double dragon = curve.toDragon(maidenGrowth);
            int i = index(dragon);
            stats.get(i).applyModifiers(entity, dragon - stages.get(i).value().growthRange().min());
        }
    }

    public static void bind(RegistryAccess registry) {
        var stage = registry.registryOrThrow(DragonStage.REGISTRY).get(MAIDEN);
        if (stage != null) ((Clock)(Object)stage).malzeno$setTimeline(new Timeline(registry));
    }

    public static Timeline timeline(RegistryAccess registry) {
        var stage = registry.registryOrThrow(DragonStage.REGISTRY).get(MAIDEN);
        var clock = (Clock)(Object)stage;
        if (clock.malzeno$timeline()==null) bind(registry);
        return clock.malzeno$timeline();
    }

    static double dragonAge(ServerPlayer player) {
        double g=DragonStateProvider.getData(player).getGrowth();
        return FormIds.MAIDEN.equals(FormIds.species(player)) ? timeline(player.registryAccess()).curve.toDragon(g) : g;
    }

    record Snapshot(Timeline timeline,double actual,double desired,boolean stopped,float fraction) {
        double growth(String target) {
            return target.equals("maiden") ? timeline.curve.toMaiden(actual) : actual;
        }
        String dragonStage() {
            return timeline.stages.get(timeline.index(actual)).key().location().toString();
        }
        void restore(ServerPlayer player,String target) {
            var h=DragonStateProvider.getData(player);
            h.isGrowthStopped=stopped;
            h.setGrowth(player,growth(target),true);
            h.setDesiredGrowth(player,target.equals("maiden") ? timeline.curve.toMaiden(desired) : desired);
            player.setHealth(fraction * player.getMaxHealth());
        }
    }

    static Snapshot snapshot(ServerPlayer player) {
        migrate(player);
        var h=DragonStateProvider.getData(player);
        var timeline=timeline(player.registryAccess());
        boolean maiden=FormIds.MAIDEN.equals(FormIds.species(player));
        return new Snapshot(timeline,dragonAge(player),
            maiden ? timeline.curve.toDragon(h.getDesiredGrowth()) : h.getDesiredGrowth(),
            h.isGrowthStopped,player.getHealth()/player.getMaxHealth());
    }

    static void migrate(ServerPlayer player) {
        var data=player.getPersistentData();
        if (data.getBoolean(MIGRATED) || !FormIds.owns(player) || !player.isAlive()) return;
        if (FormIds.MAIDEN.equals(FormIds.species(player))) {
            var t=timeline(player.registryAccess());
            var h=DragonStateProvider.getData(player);
            // Old mz_form_growth stays intact as a backup. Prefer the saved dragon age.
            var old=data.getCompound("mz_form_growth");
            double g=old.contains(FormIds.PRIMORDIAL) ? old.getDouble(FormIds.PRIMORDIAL) : t.curve.toDragon(h.getGrowth());
            new Snapshot(t,g,g,h.isGrowthStopped,player.getHealth()/player.getMaxHealth()).restore(player,"maiden");
        }
        data.putBoolean(MIGRATED,true);
    }
}
