package org.gtlcore.gtlcore.mixin.gtm;

import org.gtlcore.gtlcore.api.machine.IControllerAppearanceCache;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;

import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.annotation.RequireRerender;

import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Remembers which controller definition a part belongs to. The id is sent to the client with
 * the part's normal managed-field sync, so the renderer can still resolve the controller casing
 * after the controller's chunk has been unloaded.
 */
@Mixin(MultiblockPartMachine.class)
public abstract class MultiblockPartMachineAppearanceMixin implements IControllerAppearanceCache {

    @Unique
    @Persisted
    @DescSynced
    @RequireRerender
    private String gtlcore$controllerDefinition = "";

    @Inject(method = "addedToController", at = @At("TAIL"), remap = false)
    private void gtlcore$rememberController(IMultiController controller, CallbackInfo ci) {
        var self = (MultiblockPartMachine) (Object) this;
        this.gtlcore$controllerDefinition = controller.self().getDefinition().getId().toString();
        gtlcore$scheduleAppearanceSync(self);
    }

    @Inject(method = "removedFromController", at = @At("TAIL"), remap = false)
    private void gtlcore$forgetController(IMultiController controller, CallbackInfo ci) {
        var self = (MultiblockPartMachine) (Object) this;
        if (self.getControllers().isEmpty()) {
            this.gtlcore$controllerDefinition = "";
        }
        gtlcore$scheduleAppearanceSync(self);
    }

    /**
     * LDLib's managed-field sync is a one-shot packet sent to players currently tracking the
     * chunk. A newly placed part can still be without a client block entity when that packet is
     * sent, and the packet is silently dropped. There is no retry in the sync layer, and
     * {@code MetaMachineBlockEntity} does not override {@code getUpdatePacket()}, so placing the
     * block also does not push an update tag. Repeating the force-sync a few ticks later covers
     * that window; once the client block entity exists the update lands and its
     * {@code @RequireRerender} fields remesh the part.
     */
    private static void gtlcore$scheduleAppearanceSync(MultiblockPartMachine self) {
        if (self.isRemote() || !(self.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        for (int delay : new int[]{0, 2, 10}) {
            serverLevel.getServer().tell(new TickTask(delay, () -> {
                if (self.holder.self().isRemoved()) {
                    return;
                }
                self.holder.syncNow(true);
                self.holder.scheduleRenderUpdate();
            }));
        }
    }

    @Override
    public @Nullable String gtlcore$getControllerDefinition() {
        return this.gtlcore$controllerDefinition.isEmpty() ? null : this.gtlcore$controllerDefinition;
    }

    @Override
    public void gtlcore$rememberControllerDefinition(@Nullable String controllerDefinition) {
        this.gtlcore$controllerDefinition = controllerDefinition == null ? "" : controllerDefinition;
    }
}
