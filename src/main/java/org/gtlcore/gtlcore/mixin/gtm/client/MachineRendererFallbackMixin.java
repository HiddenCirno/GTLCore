package org.gtlcore.gtlcore.mixin.gtm.client;

import org.gtlcore.gtlcore.api.machine.IControllerAppearanceCache;
import org.gtlcore.gtlcore.mixin.gtm.MultiblockPartMachineAccessor;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.client.renderer.machine.MachineRenderer;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/**
 * The normal {@code IPartRenderer.renderReplacedPartMachine} path resolves the controller through
 * {@code part.getControllers()}, which requires the controller MetaMachine to exist on the client.
 * If a part's chunk is baked before the controller's block entity is available, the part falls back
 * to its own model and is not remeshed again when the controller arrives. Resolve the controller
 * block state directly from the synced controller position instead.
 * <p>
 * This redirects the single {@code renderReplacedPartMachine} call instead of injecting at HEAD.
 * The HEAD version asked {@code getControllers()} a second time for every part on every model
 * bake (including the normal, successful case), which showed up as rendering overhead in large
 * bases. Here the fallback only runs after the vanilla path has already failed.
 */
@Mixin(MachineRenderer.class)
public abstract class MachineRendererFallbackMixin {

    @Redirect(method = "renderMachine",
              at = @At(value = "INVOKE",
                       target = "Lcom/gregtechceu/gtceu/client/renderer/machine/MachineRenderer;renderReplacedPartMachine(Ljava/util/List;Lcom/gregtechceu/gtceu/api/machine/feature/multiblock/IMultiPart;Lnet/minecraft/core/Direction;Lnet/minecraft/core/Direction;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/Direction;Lnet/minecraft/client/resources/model/ModelState;)Z"),
              remap = false)
    private boolean gtlcore$renderReplacedPartOrFallback(MachineRenderer self, List<BakedQuad> quads,
                                                         IMultiPart part, Direction frontFacing,
                                                         @Nullable Direction side, RandomSource rand,
                                                         @Nullable Direction modelFacing, ModelState modelState) {
        if (self.renderReplacedPartMachine(quads, part, frontFacing, side, rand, modelFacing, modelState)) {
            return true;
        }
        return gtlcore$renderControllerBase(quads, part, frontFacing, side, rand);
    }

    private static boolean gtlcore$renderControllerBase(List<BakedQuad> quads, IMultiPart part,
                                                        Direction frontFacing, @Nullable Direction side,
                                                        RandomSource rand) {
        if (!(part instanceof MultiblockPartMachineAccessor accessor)) {
            return false;
        }
        MetaMachine machine = part.self();
        Level level = machine.getLevel();
        if (level == null) {
            return false;
        }
        for (BlockPos controllerPos : accessor.gtlcore$getControllerPositions()) {
            if (controllerPos == null) {
                continue;
            }
            BlockState controllerState = level.getBlockState(controllerPos);
            if (!(controllerState.getBlock() instanceof MetaMachineBlock controllerBlock)) {
                continue;
            }
            if (gtlcore$renderDefinition(quads, part, controllerBlock.definition, frontFacing, side, rand)) {
                return true;
            }
        }
        if (part instanceof IControllerAppearanceCache cache) {
            String controllerDefinition = cache.gtlcore$getControllerDefinition();
            if (controllerDefinition != null && !controllerDefinition.isEmpty()) {
                var definition = GTRegistries.MACHINES.get(new ResourceLocation(controllerDefinition));
                if (definition != null) {
                    return gtlcore$renderDefinition(quads, part, definition, frontFacing, side, rand);
                }
            }
        }
        return false;
    }

    private static boolean gtlcore$renderDefinition(List<BakedQuad> quads, IMultiPart part,
                                                    MachineDefinition definition,
                                                    Direction frontFacing, @Nullable Direction side,
                                                    RandomSource rand) {
        if (!(definition.getRenderer() instanceof MachineRenderer machineRenderer)) {
            return false;
        }
        if (part instanceof IControllerAppearanceCache cache) {
            // Cache locally as well: old saves may not carry the synced controller id,
            // and the next mesh can then work even if the controller chunk is unloaded.
            cache.gtlcore$rememberControllerDefinition(definition.getId().toString());
        }
        // IControllerRenderer's part-specific model needs a live controller, but its base
        // casing model is available from the definition alone.
        machineRenderer.renderBaseModel(quads, definition, null, frontFacing, side, rand);
        return true;
    }
}
