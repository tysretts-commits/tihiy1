package com.tihiy.mod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class Furniture {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, TihiyMod.ID);

    public static final RegistryObject<Block> WARDROBE = piece("wardrobe", 16, "Старый шкаф. Внутри истлевшая одежда.");
    public static final RegistryObject<Block> TABLE = piece("table", 14, "На столе царапины от ножа.");
    public static final RegistryObject<Block> CHAIR = piece("chair", 9, "Стул отодвинут, будто кто-то только что встал.");
    public static final RegistryObject<Block> SOFA = piece("sofa", 8, "Продавленный диван в пыли.");
    public static final RegistryObject<Block> CLOCK = piece("clock", 16, "Часы остановились на 3:15.");
    public static final RegistryObject<Block> BODY = piece("body", 4, "Не трогать. Нужно уходить.");
    public static final RegistryObject<Block> FOOTPRINTS = decal("footprints");
    public static final RegistryObject<Block> BLOOD = decal("blood");

    public static final RegistryObject<Block> LEGS = piece("legs", 4, "Не трогать. Нужно уходить.");
    public static final RegistryObject<Block> KNIFE = piece("knife", 13, "Нож вбит в пол по самую рукоять.");

    public static final RegistryObject<Block> HEAD = piece("head", 8, "Не смотреть. Нужно уходить.");

    private static RegistryObject<Block> piece(String name, int height, String text) {
        return BLOCKS.register(name, () -> new Piece(height, text,
                BlockBehaviour.Properties.of().strength(2).noOcclusion()));
    }

    private static RegistryObject<Block> decal(String name) {
        return BLOCKS.register(name, () -> new Decal(
                BlockBehaviour.Properties.of().instabreak().noCollission().noOcclusion()));
    }

    public static class Decal extends HorizontalDirectionalBlock {
        public Decal(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Block.box(0, 0, 0, 16, 1, 16);
        }
    }

    public static class Piece extends Decal {
        private final int height;
        private final String text;

        public Piece(int height, String text, BlockBehaviour.Properties properties) {
            super(properties);
            this.height = height;
            this.text = text;
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Block.box(1, 0, 1, 15, height, 15);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                     InteractionHand hand, BlockHitResult hit) {
            if (!level.isClientSide) player.displayClientMessage(Component.literal(text), true);
            return InteractionResult.SUCCESS;
        }
    }
}
