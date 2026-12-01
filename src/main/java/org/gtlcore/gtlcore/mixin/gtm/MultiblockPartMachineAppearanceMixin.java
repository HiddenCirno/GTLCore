package org.gtlcore.gtlcore.mixin.gtm;

import org.gtlcore.gtlcore.GTLCore;
import org.gtlcore.gtlcore.api.machine.IControllerAppearanceCache;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;

import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.RequireRerender;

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
    @DescSynced
    @RequireRerender
    private String gtlcore$controllerDefinition = "";

    @Inject(method = "addedToController", at = @At("TAIL"), remap = false)
    private void gtlcore$rememberController(IMultiController controller, CallbackInfo ci) {
        var self = (MultiblockPartMachine) (Object) this;
        this.gtlcore$controllerDefinition = controller.self().getDefinition().getId().toString();
        if (!self.isRemote()) {
            // Push both controllerPositions and this definition to the part's tracking chunks
            // immediately. A freshly placed part may otherwise miss the managed-field update.
            self.holder.syncNow(true);
            self.holder.scheduleRenderUpdate();
            if (self.getDefinition().getId().getPath().contains("me_export_buffer")) {
                GTLCore.LOGGER.info("gtlcore appearance: attached {} at {} to {}",
                        self.getDefinition().getId(), self.getPos(), this.gtlcore$controllerDefinition);
            }
        }
    }

    @Inject(method = "removedFromController", at = @At("TAIL"), remap = false)
    private void gtlcore$forgetController(IMultiController controller, CallbackInfo ci) {
        var self = (MultiblockPartMachine) (Object) this;
        if (self.getControllers().isEmpty()) {
            this.gtlcore$controllerDefinition = "";
        }
        if (!self.isRemote()) {
            self.holder.syncNow(true);
            self.holder.scheduleRenderUpdate();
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
