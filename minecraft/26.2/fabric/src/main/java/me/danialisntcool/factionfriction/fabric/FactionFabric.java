package me.danialisntcool.factionfriction.fabric;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.Platform;
import me.danialisntcool.factionfriction.block.FlagBlockEntity;
import me.danialisntcool.factionfriction.compat.Compat;
import me.danialisntcool.factionfriction.mc.Mc;
import me.danialisntcool.factionfriction.server.FactionCommands;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import me.danialisntcool.factionfriction.mc.Parcel;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.nio.file.Path;
import java.util.Set;

public final class FactionFabric implements ModInitializer, Platform {
    private static Block block(String name) {
        Block block = Registry.register(BuiltInRegistries.BLOCK, Mc.resource(name), ModContent.create(name,
            BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, Mc.resource(name)))));
        Registry.register(BuiltInRegistries.ITEM, Mc.resource(name), new BlockItem(block,
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, Mc.resource(name))).useBlockDescriptionPrefix()));
        return block;
    }

    @Override
    public void onInitialize() {
        Platform.use(this);
        Block flag = block(ModContent.FLAG);
        Block camp = block(ModContent.CAMP);
        Block table = block(ModContent.TABLE);
        BlockEntityType<FlagBlockEntity> cloth = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Mc.resource(ModContent.CLOTH),
            new BlockEntityType<>(FlagBlockEntity::new, Set.of(flag)));
        ModContent.bind(() -> flag, () -> camp, () -> table, () -> cloth);
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Mc.resource("main"), CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
            .title(Component.translatable(ModContent.TAB_TITLE)).icon(() -> new ItemStack(flag)).displayItems((parameters, output) -> {
                output.accept(table);
                output.accept(flag);
                output.accept(camp);
            }).build());
        PayloadTypeRegistry.serverboundPlay().register(Parcel.TYPE, Parcel.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Parcel.TYPE, Parcel.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Parcel.TYPE, (parcel, context) -> FactionMod.receive(context.player(), parcel.data()));
        ServerLifecycleEvents.SERVER_STARTED.register(FactionMod::start);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> FactionMod.stop());
        ServerTickEvents.END_SERVER_TICK.register(server -> FactionMod.tick());
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> FactionMod.left(handler.player));
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> FactionCommands.register(dispatcher));
        Compat.common();
        ClaimEvents.register();
    }

    @Override
    public Path configFolder() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public boolean loaded(String mod) {
        return FabricLoader.getInstance().isModLoaded(mod);
    }

    @Override
    public boolean dedicatedServer() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER;
    }

    @Override
    public boolean reaches(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, Parcel.TYPE);
    }

    @Override
    public void send(ServerPlayer player, byte[] payload) {
        ServerPlayNetworking.send(player, new Parcel(payload));
    }
}

