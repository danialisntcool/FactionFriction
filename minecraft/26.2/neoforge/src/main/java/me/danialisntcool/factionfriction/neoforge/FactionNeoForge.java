package me.danialisntcool.factionfriction.neoforge;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.Platform;
import me.danialisntcool.factionfriction.block.FlagBlockEntity;
import me.danialisntcool.factionfriction.compat.Compat;
import me.danialisntcool.factionfriction.core.ModInfo;
import me.danialisntcool.factionfriction.mc.Mc;
import me.danialisntcool.factionfriction.mc.Parcel;
import me.danialisntcool.factionfriction.server.FactionCommands;
import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.nio.file.Path;
import java.util.Set;

@Mod(ModInfo.ID)
public final class FactionNeoForge implements Platform {
    private final DeferredRegister<Block> blocks = DeferredRegister.create(Registries.BLOCK, ModInfo.ID);
    private final DeferredRegister<Item> items = DeferredRegister.create(Registries.ITEM, ModInfo.ID);
    private final DeferredRegister<BlockEntityType<?>> entities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ModInfo.ID);
    private final DeferredRegister<CreativeModeTab> tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ModInfo.ID);

    public FactionNeoForge(IEventBus bus) {
        Platform.use(this);
        var flag = block(ModContent.FLAG);
        var camp = block(ModContent.CAMP);
        var table = block(ModContent.TABLE);
        DeferredHolder<BlockEntityType<?>, BlockEntityType<FlagBlockEntity>> cloth = entities.register(ModContent.CLOTH,
            () -> new BlockEntityType<>(FlagBlockEntity::new, Set.of(flag.get())));
        ModContent.bind(flag, camp, table, cloth);
        tabs.register("main", () -> CreativeModeTab.builder().title(Component.translatable(ModContent.TAB_TITLE))
            .icon(() -> new ItemStack(flag.get())).displayItems((parameters, output) -> {
                output.accept(table.get());
                output.accept(flag.get());
                output.accept(camp.get());
            }).build());
        blocks.register(bus);
        items.register(bus);
        entities.register(bus);
        tabs.register(bus);
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(Compat::common));
        bus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar(Integer.toString(ModInfo.PROTOCOL))
            .playBidirectional(Parcel.TYPE, Parcel.CODEC, (parcel, context) -> {
                if (context.player() instanceof ServerPlayer player) {
                    FactionMod.receive(player, parcel.data());
                }
            }, (parcel, context) -> FactionNeoForgeClient.receive(parcel.data())));
        var events = NeoForge.EVENT_BUS;
        events.addListener((ServerStartedEvent event) -> FactionMod.start(event.getServer()));
        events.addListener((ServerStoppingEvent event) -> FactionMod.stop());
        events.addListener((ServerTickEvent.Post event) -> FactionMod.tick());
        events.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                FactionMod.left(player);
            }
        });
        ClaimEvents.register(events);
        ClaimEvents.listen(events, BreakBlockEvent.class, event -> event.getLevel() instanceof Level level
            && Guard.refusesBreaking(event.getPlayer(), level, event.getPos()));
        events.addListener((RegisterCommandsEvent event) -> FactionCommands.register(event.getDispatcher()));
        if (!dedicatedServer()) {
            FactionNeoForgeClient.start(bus);
        }
    }

    private DeferredHolder<Block, Block> block(String name) {
        DeferredHolder<Block, Block> block = blocks.register(name, () -> ModContent.create(name,
            BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, Mc.resource(name)))));
        items.register(name, () -> new BlockItem(block.get(),
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, Mc.resource(name))).useBlockDescriptionPrefix()));
        return block;
    }

    @Override
    public Path configFolder() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public boolean loaded(String mod) {
        return ModList.get().isLoaded(mod);
    }

    @Override
    public boolean dedicatedServer() {
        return FMLEnvironment.getDist() == Dist.DEDICATED_SERVER;
    }

    @Override
    public boolean reaches(ServerPlayer player) {
        return player.connection != null && player.connection.hasChannel(Parcel.TYPE);
    }

    @Override
    public void send(ServerPlayer player, byte[] payload) {
        PacketDistributor.sendToPlayer(player, new Parcel(payload));
    }
}

