package com.gmail.necnionch.myplugin.shaderegen.bukkit.world.impl;

import com.gmail.necnionch.myplugin.shaderegen.bukkit.world.WorldManager;
import com.onarandombox.MultiverseCore.MultiverseCore;
import com.onarandombox.MultiverseCore.api.MVWorldManager;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class MV2_4_Impl implements WorldManager {

    private final MVWorldManager worlds;

    public MV2_4_Impl(MVWorldManager worlds) {
        this.worlds = worlds;
    }

    public static MV2_4_Impl init() throws RuntimeException {
        try {
            Class.forName("com.onarandombox.MultiverseCore.MultiverseCore");
            return new MV2_4_Impl(JavaPlugin.getPlugin(MultiverseCore.class).getMVWorldManager());
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("Failed to load Multiverse-Core v2-4: Class not found");
        } catch (Throwable e) {
            throw new RuntimeException("Failed to load Multiverse-Core v2-4", e);
        }
    }

    @Override
    public CompletableFuture<Boolean> unloadAndRemoveWorld(String worldName) {
        worlds.deleteWorld(worldName, true, false);
        return CompletableFuture.completedFuture(!worlds.isMVWorld(worldName));
    }

    @Override
    public CompletableFuture<Boolean> importAndLoadWorld(String worldName, World.Environment environment) {
        return CompletableFuture.completedFuture(worlds.addWorld(worldName, environment, null, null, null, null));
    }

    @Override
    public @Nullable Location getSpawnLocation(String worldName) {
        return worlds.getMVWorld(worldName).getSpawnLocation();
    }

    @Override
    public boolean setSpawnLocation(String worldName, Location location) {
        worlds.getMVWorld(worldName).setSpawnLocation(location);
        return worlds.saveWorldsConfig();
    }


    @Override
    public @Nullable Object getWorldOptions(String worldName) {
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;

        Map<GameRule<?>, Object> gameRuleValues = new HashMap<>();
        for (GameRule<?> gamerule : GameRule.values()) {
            Object value = world.getGameRuleValue(gamerule);
            if (value != null && !value.equals(world.getGameRuleDefault(gamerule)))
                gameRuleValues.put(gamerule, value);
        }
        return gameRuleValues;
    }

    @Override
    public boolean applyWorldOptions(String worldName, Object optionsData) {
        if (!(optionsData instanceof Map)) return false;
        World world = Bukkit.getWorld(worldName);
        if (world == null) return false;

        @SuppressWarnings("unchecked")
        Map<GameRule<?>, Object> values = (Map<GameRule<?>, Object>) optionsData;
        for (GameRule<?> gamerule : GameRule.values()) {
            Object value = values.get(gamerule);
            setGameRule(world, (GameRule<?>) gamerule, value);
        }
        return true;
    }

    private <T> void setGameRule(World world, GameRule<T> gameRule, Object value) {
        //noinspection unchecked
        world.setGameRule(gameRule, (T) value);
    }

}
