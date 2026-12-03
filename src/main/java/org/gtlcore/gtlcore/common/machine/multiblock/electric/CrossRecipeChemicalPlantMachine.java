package org.gtlcore.gtlcore.common.machine.multiblock.electric;

import org.gtlcore.gtlcore.api.machine.multiblock.CoilWorkableElectricMultipleRecipesMachine;
import org.gtlcore.gtlcore.api.machine.trait.IRecipeCapabilityMachine;
import org.gtlcore.gtlcore.common.machine.trait.MultipleRecipesLogic;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;

import org.jetbrains.annotations.NotNull;

/**
 * Large Chemical Plant with GTLCore cross-recipe parallel.
 * <p>
 * The old {@code chemicalPlantOverclock} reduced EU/t and duration separately, then applied
 * hatch parallel and a perfect overclock. {@link MultipleRecipesLogic} works from total energy
 * instead, so the coil-tier reduction is folded into its energy multiplier: the total energy is
 * scaled by both the EU and duration factors, and the batch time is derived from that energy.
 * Each active recipe type is still processed independently, matching the other cross-recipe
 * multiblocks.
 */
public class CrossRecipeChemicalPlantMachine extends CoilWorkableElectricMultipleRecipesMachine {

    public CrossRecipeChemicalPlantMachine(IMachineBlockEntity holder) {
        super(holder);
    }

    @Override
    protected @NotNull RecipeLogic createRecipeLogic(Object @NotNull... args) {
        return new MultipleRecipesLogic(this, null) {

            @Override
            protected double getEuMultiplier() {
                int coilTier = ((CoilWorkableElectricMultiblockMachine) getMachine()).getCoilType().getTier();
                double factor = 1.0 - coilTier * 0.05;
                double reduction = (0.8 * factor) * (0.6 * factor);
                var maintenance = ((IRecipeCapabilityMachine) getParallel()).getMaintenanceMachine();
                return maintenance != null ? maintenance.getDurationMultiplier() * reduction : reduction;
            }
        };
    }
}
