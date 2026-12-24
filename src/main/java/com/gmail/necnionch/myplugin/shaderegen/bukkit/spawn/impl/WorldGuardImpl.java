package com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.impl;

import com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.ProtectionController;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import org.bukkit.Location;

import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WorldGuardImpl implements ProtectionController {

    private final Logger logger;
    private final WorldGuard worldGuard;

    public WorldGuardImpl(Logger logger, WorldGuard worldGuard) {
        this.logger = logger;
        this.worldGuard = worldGuard;
    }

    public static WorldGuardImpl init(Logger logger) throws RuntimeException {
        try {
            return new WorldGuardImpl(logger, WorldGuard.getInstance());
        } catch (Exception | LinkageError e) {
            throw new RuntimeException("Failed to load WorldGuard", e);
        }
    }

    @Override
    public void update(String regionName, Location min, Location max) {
        RegionContainer container = worldGuard.getPlatform().getRegionContainer();
        RegionManager manager = container.get(BukkitAdapter.adapt(Objects.requireNonNull(min.getWorld())));
        if (manager == null) return;

        ProtectedRegion oldRegion = manager.getRegion(regionName);
        if (oldRegion == null) {
            logger.warning("Unable to find WorldGuard region: " + regionName);
            return;
        }

        ProtectedCuboidRegion newRegion = new ProtectedCuboidRegion(oldRegion.getId(), BukkitAdapter.asBlockVector(min), BukkitAdapter.asBlockVector(max));
        newRegion.setOwners(oldRegion.getOwners());
        newRegion.setMembers(oldRegion.getMembers());
        newRegion.setFlags(oldRegion.getFlags());
        newRegion.setPriority(oldRegion.getPriority());

        ProtectedRegion parent = oldRegion.getParent();
        if (parent != null) {
            try {
                newRegion.setParent(parent);
            } catch (ProtectedRegion.CircularInheritanceException e) {
                logger.log(Level.WARNING, "Unable to set parent for WorldGuard region: " + regionName, e);
                return;
            }
        }

        manager.addRegion(newRegion);
    }

}
