package aotgates;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;

/** One block of the sliding district gate. All connected GatePanelBlocks move together. */
public class GatePanelBlock extends Block {
    public static final MapCodec<GatePanelBlock> CODEC = simpleCodec(GatePanelBlock::new);

    public GatePanelBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }
}
