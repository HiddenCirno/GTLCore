package org.gtlcore.gtlcore.mixin.gtm.client;

import org.gtlcore.gtlcore.mixin.gtm.MultiblockPartMachineAccessor;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.client.renderer.machine.IControllerRenderer;
import com.gregtechceu.gtceu.client.renderer.machine.MachineRenderer;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * The normal {@code IPartRenderer.renderReplacedPartMachine} path resolves the controller through
 * {@code part.getControllers()}, which requires the controller MetaMachine to exist on the client.
 * If a part's chunk is baked before the controller's block entity is available, the part falls back
 * to its own model and is not remeshed again when the controller arrives. Resolve the controller
 * block state directly from the synced controller position instead; the block definition and its
 * renderer are available without the block entity. Only runs on the already-failing path.
 */
@Mixin(MachineRenderer.class)
public abstract class MachineRendererFallbackMixin {

    @Inject(method = "renderMachine", at = @At("HEAD"), cancellable = true, remap = false)
    private void gtlcore$fallbackPartAppearance(List<BakedQuad> quads, MachineDefinition definition,
                                                @Nullable MetaMachine machine, Direction frontFacing,
                                                @Nullable Direction side, RandomSource rand,
                                                @Nullable Direction modelFacing, ModelState modelState,
                                                CallbackInfo ci) {
        if (!(machine instanceof IMultiPart part) || !part.replacePartModelWhenFormed() ||
                !part.getControllers().isEmpty() ||
                !(part instanceof MultiblockPartMachineAccessor accessor)) {
            return;
        }
        Level level = machine.getLevel();
        if (level == null) {
            return;
        }
        for (BlockPos controllerPos : accessor.gtlcore$getControllerPositions()) {
            if (controllerPos == null) {
                continue;
            }
            BlockState controllerState = level.getBlockState(controllerPos);
            if (!(controllerState.getBlock() instanceof MetaMachineBlock controllerBlock)) {
                continue;
            }
            var renderer = controllerBlock.definition.getRenderer();
            if (renderer instanceof IControllerRenderer) {
                // Needs a live IMultiController for its part-specific model.
                continue;
            }
            if (renderer instanceof MachineRenderer machineRenderer) {
                machineRenderer.renderBaseModel(quads, controllerBlock.definition, null, frontFacing, side, rand);
                ci.cancel();
                return;
            }
        }
    }
}
