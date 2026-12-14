package demo;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockEvent;

// Stable indices are persisted in the block state. Only append to this list.
final class HoneyFloor extends HoneyBlock {
    private static final List<Block> BASE = List.of(Blocks.GRASS_BLOCK,Blocks.DIRT,Blocks.STONE,
        Blocks.COBBLESTONE,Blocks.DEEPSLATE,Blocks.NETHERRACK,Blocks.END_STONE,Blocks.COARSE_DIRT,
        Blocks.ANDESITE,Blocks.GRANITE,Blocks.DIORITE,Blocks.SANDSTONE,Blocks.OAK_PLANKS,
        Blocks.SPRUCE_PLANKS,Blocks.STONE_BRICKS,Blocks.COBBLED_DEEPSLATE);
    private static final IntegerProperty ORIGINAL=IntegerProperty.create("original",0,BASE.size()-1);

    HoneyFloor() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.HONEY_BLOCK).strength(-1f,3600000f)
            .noLootTable().pushReaction(PushReaction.BLOCK));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(ORIGINAL);
    }

    static void place(ServerPlayer p,BlockPos pos,ItemStack stack) {
        ServerLevel level=p.serverLevel();
        if(!ThrowExtras.allows(p,pos,stack)) return;
        var old=level.getBlockState(pos);
        int id=BASE.indexOf(old.getBlock());
        if(id<0 || old!=old.getBlock().defaultBlockState() || old.hasBlockEntity()
            || !level.getBlockState(pos.above()).isAir()) return;
        if(NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level,pos,old,p)).isCanceled()
            || level.getBlockState(pos)!=old) return;
        var before=BlockSnapshot.create(level.dimension(),level,pos);
        var honey=Assets.HONEY_FLOOR.get().defaultBlockState().setValue(ORIGINAL,id);
        if(!level.setBlock(pos,honey,Block.UPDATE_CLIENTS))return;
        if(EventHooks.onBlockPlace(p,before,Direction.UP)) {
            if(level.getBlockState(pos)==honey) before.restore();
            return;
        }
        level.updateNeighborsAt(pos,honey.getBlock());
    }

    @Override protected void onPlace(BlockState state,Level level,BlockPos pos,BlockState old,boolean moving) {
        if(!level.isClientSide) level.scheduleTick(pos,this,200);
    }

    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        if(level.getBlockState(pos)==state)
            level.setBlockAndUpdate(pos,BASE.get(state.getValue(ORIGINAL)).defaultBlockState());
    }
}

