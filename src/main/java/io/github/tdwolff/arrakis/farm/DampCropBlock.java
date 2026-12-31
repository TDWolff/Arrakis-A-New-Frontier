package io.github.tdwolff.arrakis.farm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisGear;
import io.github.tdwolff.arrakis.registry.FarmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Something planted in damp sand, which does the growing for it: a sand tuber, or a stick that turns into a scrub bush. */
public final class DampCropBlock extends BushBlock {
    public static final MapCodec<DampCropBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.BOOL.fieldOf("bush").forGetter(crop -> crop.bush), propertiesCodec()).apply(instance, DampCropBlock::new));

    public static final int RIPE = 3;
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, RIPE);

    private static final VoxelShape[] TUBER = {box(5, 0, 5, 11, 3, 11), box(4, 0, 4, 12, 4, 12), box(2, 0, 2, 14, 5, 14), box(1, 0, 1, 15, 7, 15)};
    private static final VoxelShape[] BUSH = {box(6, 0, 6, 10, 5, 10), box(5, 0, 5, 11, 8, 11), box(3, 0, 3, 13, 11, 13), box(2, 0, 2, 14, 13, 14)};

    private final boolean bush;

    public DampCropBlock(boolean bush, Properties properties) {
        super(properties);
        this.bush = bush;
        registerDefaultState(defaultBlockState().setValue(AGE, 0));
    }

    @Override
    protected MapCodec<DampCropBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    boolean isRipe(BlockState state) {
        return state.getValue(AGE) == RIPE;
    }

    /** A grown cutting is a bush like any other. */
    BlockState atAge(int age) {
        return bush && age == RIPE ? ArrakisBlocks.SCRUB_BUSH.get().defaultBlockState() : defaultBlockState().setValue(AGE, age);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (bush ? BUSH : TUBER)[state.getValue(AGE)];
    }

    @Override
    protected boolean mayPlaceOn(BlockState ground, BlockGetter level, BlockPos pos) {
        return ground.is(FarmBlocks.DAMP_SAND);
    }

    /** The plant hides most of its sand, so thatch can be laid through it. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        BlockState ground = level.getBlockState(pos.below());
        return ground.is(FarmBlocks.DAMP_SAND) ? DampSandBlock.tend(stack, ground, level, pos.below(), player, false)
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return bush ? new ItemStack(Items.STICK) : ArrakisGear.SAND_TUBER.toStack();
    }
}
