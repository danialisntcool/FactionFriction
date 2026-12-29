package me.danialisntcool.factionfriction.neoforge;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.compat.Compat;
import me.danialisntcool.factionfriction.compat.TaczLink;
import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import java.util.function.Predicate;

final class ClaimEvents {
    static void register(IEventBus events) {
        listen(events, BlockEvent.EntityPlaceEvent.class, event -> event.getLevel() instanceof Level level
            && Guard.refusesBuilding(event.getEntity(), level, event.getPos()));
        listen(events, BlockEvent.BlockToolModificationEvent.class, event -> !event.isSimulated() && event.getLevel() instanceof Level level
            && Guard.refusesBuilding(event.getPlayer(), level, event.getPos()));
        listen(events, BlockEvent.FarmlandTrampleEvent.class, event -> Guard.stopsGriefing(event.getEntity(), event.getPos()));
        listen(events, PlayerInteractEvent.RightClickBlock.class, event -> Guard.refusesUsing(event.getEntity(), event.getLevel(), event.getPos()));
        listen(events, PlayerInteractEvent.LeftClickBlock.class, event -> Guard.refusesBreaking(event.getEntity(), event.getLevel(), event.getPos())
            && !Guard.contested(event.getLevel(), event.getPos()));
        listen(events, PlayerInteractEvent.EntityInteract.class, event -> Guard.stopsTouching(event.getEntity(), event.getTarget(), false));
        listen(events, AttackEntityEvent.class, event -> Guard.stopsTouching(event.getEntity(), event.getTarget(), true));
        listen(events, BonemealEvent.class, event -> Guard.refusesBuilding(event.getPlayer(), event.getLevel(), event.getPos()));
        listen(events, LivingDestroyBlockEvent.class, event -> Guard.stopsGriefing(event.getEntity(), event.getPos()));
        listen(events, LivingIncomingDamageEvent.class, event -> Guard.stopsDamage(event.getEntity(), event.getSource()));
        events.addListener(EventPriority.HIGHEST, (EntityMobGriefingEvent event) -> {
            if (event.getEntity() != null && Guard.refusesGriefing(event.getEntity())) {
                event.setCanGrief(false);
            }
        });
        events.addListener(EventPriority.LOWEST, (ExplosionEvent.Detonate event) -> Guard.filterExplosion(event.getLevel(),
            event.getExplosion().getDirectSourceEntity(), event.getExplosion().getIndirectSourceEntity(), null, event.getAffectedBlocks()));
        listen(events, ServerChatEvent.class, event -> FactionMod.divertsChat(event.getPlayer(), event.getRawText()));
        Compat.install("tacz", () -> TaczLink.install((type, refuses) -> listen(events, type.asSubclass(Event.class), refuses::test)));
    }

    static <T extends Event> void listen(IEventBus events, Class<T> type, Predicate<T> refuses) {
        events.addListener(EventPriority.HIGHEST, false, type, event -> {
            if (refuses.test(event)) {
                ((ICancellableEvent) event).setCanceled(true);
            }
        });
    }

    private ClaimEvents() {}
}
