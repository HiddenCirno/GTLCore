package org.gtlcore.gtlcore.common.machine.trait;

import org.gtlcore.gtlcore.common.data.GTLRecipeTypes;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

/**
 * Recipe logic for the space-elevator resource modules.
 * <p>
 * The no-fuel fallback recipe ({@link SpaceModuleDryRecipeLogic}) has no fluid inputs.
 * A normal recipe is cached and reused by {@link RecipeLogic}, so without this nudge a
 * module that has started a dry craft would keep using the dry recipe even after fuel
 * is supplied again. Marking the dry recipe dirty before {@link #onRecipeFinish()}
 * forces a fresh recipe search, which picks the fueled recipe when fuel is available
 * and falls back to the dry recipe otherwise.
 */
public class SpaceModuleRecipeLogic extends RecipeLogic {

    public SpaceModuleRecipeLogic(IRecipeLogicMachine machine) {
        super(machine);
    }

    @Override
    public void onRecipeFinish() {
        GTRecipe finished = getLastRecipe();
        // Re-search only when some input fluid appeared. With truly empty tanks the dry
        // recipe is reused without walking the recipe list again.
        if (isDryFallback(finished) && hasInputFluid()) {
            markLastRecipeDirty();
        }
        super.onRecipeFinish();
    }

    @Override
    public void findAndHandleRecipe() {
        // Covers the idle case (output full / machine disabled) where lastRecipe can be
        // reused without passing through onRecipeFinish().
        if (isDryFallback(getLastRecipe()) && hasInputFluid()) {
            markLastRecipeDirty();
        }
        super.findAndHandleRecipe();
    }

    private static boolean isDryFallback(GTRecipe recipe) {
        return recipe != null &&
                (recipe.getType() == GTLRecipeTypes.MINER_MODULE_RECIPES ||
                        recipe.getType() == GTLRecipeTypes.DRILLING_MODULE_RECIPES) &&
                recipe.getInputContents(FluidRecipeCapability.CAP).isEmpty();
    }

    private boolean hasInputFluid() {
        var handlers = machine.getCapabilitiesProxy().get(IO.IN, FluidRecipeCapability.CAP);
        if (handlers == null) {
            return false;
        }
        for (IRecipeHandler<?> handler : handlers) {
            if (handler.getTotalContentAmount() > 0) {
                return true;
            }
        }
        return false;
    }
}
