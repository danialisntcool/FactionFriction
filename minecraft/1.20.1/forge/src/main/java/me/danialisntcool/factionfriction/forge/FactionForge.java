package me.danialisntcool.factionfriction.forge;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.Platform;
import me.danialisntcool.factionfriction.block.FlagBlockEntity;
import me.danialisntcool.factionfriction.compat.Compat;
import me.danialisntcool.factionfriction.core.ModInfo;
import me.danialisntcool.factionfriction.mc.Mc;
import me.danialisntcool.factionfriction.server.FactionCommands;
import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.nio.file.Path;
import java.util.Optional;

@Mod(ModInfo.ID)
public final class FactionForge implements Platform {
    public record ToServerParcel(byte[] data) {}

    public record ToClientParcel(byte[] data) {}

    private static final String PROTOCOL = Integer.toString(ModInfo.PROTOCOL);
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(Mc.resource("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private final DeferredRegister<Block> blocks = DeferredRegister.create(Registries.BLOCK, ModInfo.ID);
    private final DeferredRegister<Item> items = DeferredRegister.create(Registries.ITEM, ModInfo.ID);
    private final DeferredRegister<BlockEntityType<?>> entities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ModInfo.ID);
    private final DeferredRegister<CreativeModeTab> tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ModInfo.ID);

    public FactionForge() {
        Platform.use(this);
        var flag = block(ModContent.FLAG);
        var camp = block(ModContent.CAMP);
        var table = block(ModContent.TABLE);
        RegistryObject<BlockEntityType<FlagBlockEntity>> cloth = entities.register(ModContent.CLOTH,
            () -> BlockEntityType.Builder.of(FlagBlockEntity::new, flag.get()).build(null));
        ModContent.bind(flag, camp, table, cloth);
        tabs.register("main", () -> CreativeModeTab.builder().title(Component.translatable(ModContent.TAB_TITLE))
            .icon(() -> new ItemStack(flag.get())).displayItems((parameters, output) -> {
                output.accept(table.get());
                output.accept(flag.get());
                output.accept(camp.get());
            }).build());
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        blocks.register(bus);
        items.register(bus);
        entities.register(bus);
        tabs.register(bus);
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(Compat::common));
        network();
        var events = MinecraftForge.EVENT_BUS;
        events.addListener((ServerStartedEvent event) -> FactionMod.start(event.getServer()));
        events.addListener((ServerStoppingEvent event) -> FactionMod.stop());
        events.addListener((TickEvent.ServerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                FactionMod.tick();
            }
        });
        events.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                FactionMod.left(player);
            }
        });
        ClaimEvents.register(events);
        ClaimEvents.listen(events, BlockEvent.BreakEvent.class, event -> event.getLevel() instanceof Level level
            && Guard.refusesBreaking(event.getPlayer(), level, event.getPos()));
        events.addListener((RegisterCommandsEvent event) -> FactionCommands.register(event.getDispatcher()));
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> FactionForgeClient.start(bus));
    }

    private RegistryObject<Block> block(String name) {
        RegistryObject<Block> block = blocks.register(name, () -> ModContent.create(name, BlockBehaviour.Properties.of()));
        items.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static void network() {
        CHANNEL.registerMessage(0, ToServerParcel.class, (parcel, buffer) -> buffer.writeByteArray(parcel.data),
            (FriendlyByteBuf buffer) -> new ToServerParcel(buffer.readByteArray()), (parcel, context) -> {
                ServerPlayer sender = context.get().getSender();
                context.get().enqueueWork(() -> FactionMod.receive(sender, parcel.data));
                context.get().setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, ToClientParcel.class, (parcel, buffer) -> buffer.writeByteArray(parcel.data),
            (FriendlyByteBuf buffer) -> new ToClientParcel(buffer.readByteArray()), (parcel, context) -> {
                context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> FactionForgeClient.receive(parcel.data)));
                context.get().setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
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
        return FMLEnvironment.dist == Dist.DEDICATED_SERVER;
    }

    @Override
    public boolean reaches(ServerPlayer player) {
        return player.connection != null && CHANNEL.isRemotePresent(player.connection.connection);
    }

    @Override
    public void send(ServerPlayer player, byte[] payload) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ToClientParcel(payload));
    }
}
