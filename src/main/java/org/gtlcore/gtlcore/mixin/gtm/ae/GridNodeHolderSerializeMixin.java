package org.gtlcore.gtlcore.mixin.gtm.ae;

import com.gregtechceu.gtceu.integration.ae2.machine.trait.GridNodeHolder;
import com.gregtechceu.gtceu.integration.ae2.utils.SerializableManagedGridNode;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.server.ServerLifecycleHooks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * LDLib's async sync thread walks every non-lazy managed field, including
 * {@code GridNodeHolder.mainNode} (a {@code @ReadOnlyManaged} field), and calls its serialize
 * method to detect changes. Saving an AE2 grid node reaches AE2LT's
 * {@code WirelessEnergyGridService.saveNodeData()}, whose {@code WirelessEnergyLedger.get()}
 * enforces {@code MinecraftServer.isSameThread()} and throws on the LDLib async thread. That
 * exception aborts the whole per-block-entity {@code asyncTick()} before it checks
 * {@code hasDirtySyncFields()}, so fields such as {@code controllerPositions} are never sent.
 * <p>
 * The serialized tag is only used for dirty detection here; the actual persistence path runs on
 * the server thread. Return the last server-thread snapshot on other threads so the async field
 * walk cannot throw, without changing what is saved or how the AE2 grid behaves.
 */
@Mixin(GridNodeHolder.class)
public abstract class GridNodeHolderSerializeMixin {

    @Unique
    private volatile CompoundTag gtlcore$cachedNodeTag;

    @Inject(method = "serializeGridNode", at = @At("HEAD"), cancellable = true, remap = false)
    private void gtlcore$serializeOffServerThread(SerializableManagedGridNode node,
                                                   CallbackInfoReturnable<CompoundTag> cir) {
        if (gtlcore$isServerThread()) {
            return;
        }
        CompoundTag cached = this.gtlcore$cachedNodeTag;
        cir.setReturnValue(cached == null ? new CompoundTag() : cached.copy());
    }

    @Inject(method = "serializeGridNode", at = @At("RETURN"), remap = false)
    private void gtlcore$cacheServerThreadTag(SerializableManagedGridNode node,
                                              CallbackInfoReturnable<CompoundTag> cir) {
        if (!gtlcore$isServerThread()) {
            return;
        }
        CompoundTag result = cir.getReturnValue();
        this.gtlcore$cachedNodeTag = result == null ? null : result.copy();
    }

    @Unique
    private static boolean gtlcore$isServerThread() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server != null && server.isSameThread();
    }
}
