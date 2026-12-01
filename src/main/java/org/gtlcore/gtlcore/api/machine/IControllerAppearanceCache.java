package org.gtlcore.gtlcore.api.machine;

import org.jetbrains.annotations.Nullable;

/**
 * Client-side cache of the multiblock controller definition that a part belongs to.
 * <p>
 * The normal part renderer needs a live controller block entity. A part can be meshed while
 * its controller's chunk is not loaded on the client, in which case there is no way to resolve
 * the controller renderer from the world. The server records the controller definition id on
 * the part; it is synced with the part's managed fields, so the renderer can rebuild the
 * controller casing model even when the controller block entity is absent.
 */
public interface IControllerAppearanceCache {

    @Nullable
    String gtlcore$getControllerDefinition();

    void gtlcore$rememberControllerDefinition(@Nullable String controllerDefinition);
}
