package io.github.tdwolff.arrakis.farm;

import com.mojang.serialization.MapCodec;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisGear;
import io.github.tdwolff.arrakis.registry.FarmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Dune sand that someone poured a drink on. The only ground that anything can be grown in. Wet sand sticks together, so it doesn't fall. */
public final class DampSandBlock extends BaseEntityBlock {
    public static final MapCodec<DampSandBlock> CODEC = simpleCodec(DampSandBlock::new);

    public static final int DRY = 0;
    public static final int DRYING = 1;
    public static final int WET = 2;
    /** Dry only while a plant is waiting for water. Otherwise it goes back to being dune sand. */
    public static final IntegerProperty WETNESS = IntegerProperty.create("wetness", DRY, WET);
    /** Whether thatch keeps the sun off. */
    public static final BooleanProperty COVERED = BooleanProperty.create("covered");

    public DampSandBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(WETNESS, WET).setValue(COVERED, false));
    }

    @Override
    protected MapCodec<DampSandBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WETNESS, COVERED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DampSandBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, FarmBlocks.DAMP_SAND_ENTITY.get(), DampSandBlockEntity::tick);
    }

    /** Whether a drink would do any good here. */
    public static boolean isThirsty(BlockState state) {
        return state.is(ArrakisBlocks.DUNE_SAND) || state.is(FarmBlocks.DAMP_SAND) && state.getValue(WETNESS) < WET;
    }

    /** Soaks dune sand or damp sand. Does nothing to anything else. */
    public static void water(Level level, BlockPos pos) {
        if (level.getBlockState(pos).is(ArrakisBlocks.DUNE_SAND)) {
            level.setBlockAndUpdate(pos, FarmBlocks.DAMP_SAND.get().defaultBlockState());
        } else if (level.getBlockEntity(pos) instanceof DampSandBlockEntity sand) {
            sand.soak();
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return tend(stack, state, level, pos, player, hit.getDirection() == Direction.UP);
    }

    /** Lays thatch, or plants something. */
    static ItemInteractionResult tend(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, boolean fromAbove) {
        if (!player.mayBuild()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.is(ArrakisBlocks.DESERT_FIBRE) && !state.getValue(COVERED)) {
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos, state.setValue(COVERED, true));
                level.playSound(null, pos, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 1, 0.8F);
                stack.consume(1, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        DampCropBlock crop = stack.is(ArrakisGear.SAND_TUBER) ? FarmBlocks.SAND_TUBER_CROP.get()
                : stack.is(Items.STICK) ? FarmBlocks.SCRUB_CUTTING.get() : null;
        if (crop != null && fromAbove && level.isEmptyBlock(pos.above())) {
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos.above(), crop.defaultBlockState());
                level.playSound(null, pos.above(), SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1, 0.9F);
                stack.consume(1, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** A harvest shows as soon as it is taken. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        super.neighborChanged(state, level, pos, block, from, moved);
        if (!level.isClientSide && from.equals(pos.above()) && level.getBlockEntity(pos) instanceof DampSandBlockEntity sand) {
            sand.checkPlant();
        }
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return ArrakisBlocks.DUNE_SAND.toStack();
    }
}
