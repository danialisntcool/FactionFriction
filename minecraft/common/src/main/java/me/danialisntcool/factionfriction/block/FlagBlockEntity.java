package me.danialisntcool.factionfriction.block;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.compat.Compat;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

public final class FlagBlockEntity extends ModBlockEntity {
    private UUID faction;

    public FlagBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.cloth(), pos, state);
    }

    public UUID faction() {
        return faction;
    }

    static void assign(Level level, BlockPos pos, LivingEntity placer) {
        if (placer instanceof ServerPlayer player && FactionMod.server() != null
            && level.getBlockEntity(pos) instanceof FlagBlockEntity cloth) {
            cloth.faction = FactionMod.server().realm.factionId(Compat.persona(player));
            cloth.setChanged();
            level.sendBlockUpdated(pos, cloth.getBlockState(), cloth.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected String data() {
        return faction == null ? "" : faction.toString();
    }

    @Override
    protected void data(String text) {
        try {
            faction = text.isEmpty() ? null : UUID.fromString(text);
        } catch (IllegalArgumentException invalid) {
            faction = null;
        }
    }
}
