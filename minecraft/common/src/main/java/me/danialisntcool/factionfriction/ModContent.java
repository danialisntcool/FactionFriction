package me.danialisntcool.factionfriction;

import me.danialisntcool.factionfriction.block.FactionTableBlock;
import me.danialisntcool.factionfriction.block.FlagBlock;
import me.danialisntcool.factionfriction.block.FlagBlockEntity;
import me.danialisntcool.factionfriction.block.SiegeCampBlock;
import me.danialisntcool.factionfriction.core.ModInfo;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.function.Supplier;

public final class ModContent {
    public static final String FLAG = "faction_flag";
    public static final String CAMP = "siege_camp";
    public static final String TABLE = "faction_table";
    public static final String CLOTH = "cloth";
    public static final String TAB_TITLE = "itemGroup." + ModInfo.ID;

    private static Supplier<? extends Block> flag;
    private static Supplier<? extends Block> camp;
    private static Supplier<? extends Block> table;
    private static Supplier<BlockEntityType<FlagBlockEntity>> cloth;

    public static void bind(Supplier<? extends Block> flagBlock, Supplier<? extends Block> campBlock, Supplier<? extends Block> tableBlock,
                            Supplier<BlockEntityType<FlagBlockEntity>> clothType) {
        flag = flagBlock;
        camp = campBlock;
        table = tableBlock;
        cloth = clothType;
    }

    public static Block flag() {
        return flag.get();
    }

    public static Block camp() {
        return camp.get();
    }

    public static Block table() {
        return table.get();
    }

    public static BlockEntityType<FlagBlockEntity> cloth() {
        return cloth.get();
    }

    public static Block create(String name, BlockBehaviour.Properties base) {
        var properties = base.noOcclusion().pushReaction(PushReaction.BLOCK);
        return switch (name) {
            case FLAG -> new FlagBlock(properties.mapColor(MapColor.METAL).sound(SoundType.METAL).strength(2, 6));
            case CAMP -> new SiegeCampBlock(properties.mapColor(MapColor.COLOR_BROWN).sound(SoundType.WOOL).strength(3, 1200));
            case TABLE -> new FactionTableBlock(properties.mapColor(MapColor.COLOR_BROWN).sound(SoundType.NETHERITE_BLOCK).strength(3, 1200));
            default -> throw new IllegalArgumentException(name);
        };
    }

    private ModContent() {}
}
