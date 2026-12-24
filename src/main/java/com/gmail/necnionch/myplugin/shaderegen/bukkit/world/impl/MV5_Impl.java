package com.gmail.necnionch.myplugin.shaderegen.bukkit.world.impl;

import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.mvplugins.multiverse.core.MultiverseCoreApi;
import org.mvplugins.multiverse.core.world.LoadedMultiverseWorld;
import org.mvplugins.multiverse.core.world.MultiverseWorld;
import org.mvplugins.multiverse.core.world.WorldManager;
import org.mvplugins.multiverse.core.world.helpers.DataStore;
import org.mvplugins.multiverse.core.world.helpers.DataTransfer;
import org.mvplugins.multiverse.core.world.options.ImportWorldOptions;
import org.mvplugins.multiverse.core.world.options.KeepWorldSettingsOptions;
import org.mvplugins.multiverse.core.world.options.RegenWorldOptions;

import java.util.concurrent.CompletableFuture;

public class MV5_Impl implements com.gmail.necnionch.myplugin.shaderegen.bukkit.world.WorldManager {

    private final WorldManager worlds;

    public MV5_Impl(MultiverseCoreApi coreApi) {
        this.worlds = coreApi.getWorldManager();
    }

    public static MV5_Impl init() throws RuntimeException {
        try {
            Class.forName("org.mvplugins.multiverse.core.MultiverseCoreApi");
            return new MV5_Impl(MultiverseCoreApi.get());
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("Failed to load Multiverse-Core v5: Class not found");
        } catch (Exception e) {
            throw new RuntimeException("Failed to load Multiverse-Core v5: " + e.getMessage());
        }
    }

    @Override
    public CompletableFuture<Boolean> unloadAndRemoveWorld(String worldName) {
        CompletableFuture<Boolean> f = new CompletableFuture<>();
        worlds.removeWorld(worldName)
                .thenRun(() -> f.complete(!worlds.isLoadedWorld(worldName)));
        return f;
    }

    @Override
    public CompletableFuture<Boolean> importAndLoadWorld(String worldName, World.Environment environment) {
        CompletableFuture<Boolean> f = new CompletableFuture<>();
        worlds.importWorld(ImportWorldOptions.worldName(worldName).environment(environment))
                .onSuccess(world -> {
                    f.complete(true);
                })
                .onFailure(() -> f.complete(false));
        return f;
    }

    @Override
    public Location getSpawnLocation(String worldName) {
        return worlds.getWorld(worldName)
                .map(MultiverseWorld::getSpawnLocation)
                .getOrNull();
    }

    @Override
    public boolean setSpawnLocation(String worldName, Location location) {
        return worlds.getWorld(worldName)
                .toTry()
                .flatMap(w -> w.setSpawnLocation(location))
                .flatMap(v -> worlds.saveWorldsConfig())
                .isSuccess();
    }


    @Override
    public @Nullable DataTransfer<LoadedMultiverseWorld> getWorldOptions(String worldName) {
        return worlds.getLoadedWorld(worldName)
                .map(w -> transferData(RegenWorldOptions.world(w).keepGameRule(true).keepWorldConfig(true), w))
                .getOrNull();
    }

    @Override
    public boolean applyWorldOptions(String worldName, Object optionsData) {
        if (!(optionsData instanceof DataTransfer<?>)) return false;
        //noinspection unchecked
        DataTransfer<LoadedMultiverseWorld> dataTransfer = (DataTransfer<LoadedMultiverseWorld>) optionsData;

        return worlds.getLoadedWorld(worldName)
                .peek(dataTransfer::pasteAllTo)
                .getOrNull() != null;
    }

    private DataTransfer<LoadedMultiverseWorld> transferData(@NotNull KeepWorldSettingsOptions options, @NotNull LoadedMultiverseWorld world) {
        DataTransfer<LoadedMultiverseWorld> dataTransfer = new DataTransfer<>();

        if (options.keepWorldConfig()) {
            dataTransfer.addDataStore(new DataStore.WorldConfigStore(), world);
        }
        if (options.keepGameRule()) {
            dataTransfer.addDataStore(new DataStore.GameRulesStore(), world);
        }
        if (options.keepWorldBorder()) {
            dataTransfer.addDataStore(new DataStore.WorldBorderStore(), world);
        }

        return dataTransfer;
    }

}
