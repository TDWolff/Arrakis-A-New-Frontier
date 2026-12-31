package io.github.tdwolff.arrakis.nature;

import com.mojang.serialization.MapCodec;
import io.github.tdwolff.arrakis.character.Background;
import io.github.tdwolff.arrakis.character.Character;
import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Dry scrub that grows on sand beside rocks. Gives fibre and sticks. */
public class ScrubBushBlock extends BushBlock {
    public static final MapCodec<ScrubBushBlock> CODEC = simpleCodec(ScrubBushBlock::new);

    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 13, 14);

    public ScrubBushBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<ScrubBushBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** A Planetologist always gets three things out of one. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (params.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof Player player && Characters.of(player) instanceof Character character
                && character.background() == Background.PLANETOLOGIST) {
            int fibre = 1 + player.getRandom().nextInt(2);
            return List.of(ArrakisBlocks.DESERT_FIBRE.toStack(fibre), new ItemStack(Items.STICK, 3 - fibre));
        }
        return super.getDrops(state, params);
    }

    @Override
    protected boolean mayPlaceOn(BlockState ground, BlockGetter level, BlockPos pos) {
        return ground.is(BlockTags.SAND);
    }
}
