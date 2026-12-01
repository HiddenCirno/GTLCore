package org.gtlcore.gtlcore.common.machine.trait;

import org.gtlcore.gtlcore.common.data.GTLRecipeTypes;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.Content;

import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Allows the space-elevator resource modules to keep running without rocket fuel.
 * <p>
 * The normal recipes require a rocket-fuel fluid input, so they never match when the
 * fuel tank is empty. This fallback is only consulted after all normal recipes have
 * failed; it clones a matching recipe, removes its fluid inputs and doubles the base
 * duration. The module's own recipe modifier then applies the usual elevator-tier
 * duration reduction, parallelism and overclocking on top of that doubled duration.
 */
public final class SpaceModuleDryRecipeLogic implements GTRecipeType.ICustomRecipeLogic {

    public static final SpaceModuleDryRecipeLogic INSTANCE = new SpaceModuleDryRecipeLogic();

    private RecipeManager cachedManager;
    private final Map<GTRecipeType, List<GTRecipe>> cachedRecipes = new IdentityHashMap<>();

    private SpaceModuleDryRecipeLogic() {}

    @Override
    public @Nullable GTRecipe createCustomRecipe(IRecipeCapabilityHolder holder) {
        if (!(holder instanceof MetaMachine machine) || !(machine instanceof IRecipeLogicMachine logicMachine)) {
            return null;
        }
        GTRecipeType recipeType = logicMachine.getRecipeType();
        if (recipeType != GTLRecipeTypes.MINER_MODULE_RECIPES &&
                recipeType != GTLRecipeTypes.DRILLING_MODULE_RECIPES) {
            return null;
        }
        Level level = machine.getLevel();
        if (level == null) {
            return null;
        }

        for (GTRecipe original : recipesFor(level, recipeType)) {
            GTRecipe dry = original.copy();
            dry.inputs.remove(FluidRecipeCapability.CAP);
            dry.tickInputs.remove(FluidRecipeCapability.CAP);
            dry.inputChanceLogics.remove(FluidRecipeCapability.CAP);
            dry.tickInputChanceLogics.remove(FluidRecipeCapability.CAP);
            dry.duration = (int) Math.min(Integer.MAX_VALUE, (long) original.duration * 2L);

            // Cheap item-only pre-filter: the circuit and drone inputs are what actually
            // select the recipe. The full match below also checks energy and output space.
            Map<RecipeCapability<?>, List<Content>> itemInputs = new HashMap<>(1);
            itemInputs.put(ItemRecipeCapability.CAP, dry.getInputContents(ItemRecipeCapability.CAP));
            if (!dry.matchRecipeContents(IO.IN, holder, itemInputs, false).isSuccess()) {
                continue;
            }
            if (dry.matchRecipe(holder).isSuccess() && dry.matchTickRecipe(holder).isSuccess()) {
                return dry;
            }
        }
        return null;
    }

    private List<GTRecipe> recipesFor(Level level, GTRecipeType recipeType) {
        RecipeManager manager = level.getRecipeManager();
        if (manager != cachedManager) {
            cachedManager = manager;
            cachedRecipes.clear();
        }
        return cachedRecipes.computeIfAbsent(recipeType, type -> {
            List<GTRecipe> recipes = new ArrayList<>();
            for (Recipe<?> recipe : manager.getRecipes()) {
                if (recipe instanceof GTRecipe gtRecipe && !gtRecipe.isFuel && gtRecipe.getType() == type) {
                    recipes.add(gtRecipe);
                }
            }
            return recipes;
        });
    }
}
