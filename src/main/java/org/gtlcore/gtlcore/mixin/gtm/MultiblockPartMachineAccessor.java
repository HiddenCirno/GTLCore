package org.gtlcore.gtlcore.mixin.gtm;

import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;

import net.minecraft.core.BlockPos;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Set;

@Mixin(MultiblockPartMachine.class)
public interface MultiblockPartMachineAccessor {

    @Accessor(value = "controllerPositions", remap = false)
    Set<BlockPos> gtlcore$getControllerPositions();
}
