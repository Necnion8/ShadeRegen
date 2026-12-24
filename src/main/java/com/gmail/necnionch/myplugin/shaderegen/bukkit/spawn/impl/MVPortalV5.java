package com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.impl;

import com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.PortalController;
import org.bukkit.Location;
import org.bukkit.plugin.java.JavaPlugin;
import org.mvplugins.multiverse.core.MultiverseCoreApi;
import org.mvplugins.multiverse.core.world.LoadedMultiverseWorld;
import org.mvplugins.multiverse.core.world.WorldManager;
import org.mvplugins.multiverse.portals.MVPortal;
import org.mvplugins.multiverse.portals.MultiversePortals;
import org.mvplugins.multiverse.portals.MultiversePortalsApi;
import org.mvplugins.multiverse.portals.PortalLocation;
import org.mvplugins.multiverse.portals.utils.PortalManager;

import java.util.logging.Level;
import java.util.logging.Logger;

public class MVPortalV5 implements PortalController {

    private final Logger logger;
    private final WorldManager worlds;
    private final PortalManager portals;

    public MVPortalV5(Logger logger, MultiverseCoreApi coreApi, MultiversePortalsApi portalsApi) {
        this.logger = logger;
        this.worlds = coreApi.getWorldManager();
        this.portals = portalsApi.getPortalManager();
    }

    public static MVPortalV5 init(Logger logger) throws RuntimeException {
        try {
            JavaPlugin mvp = JavaPlugin.getPlugin(MultiversePortals.class);
            if (mvp.getDescription().getVersion().startsWith("5.0.") || mvp.getDescription().getVersion().startsWith("5.1.")) {
                throw new RuntimeException("Multiverse-Portals v5.2 or later is required");
            }

            return new MVPortalV5(
                    logger,
                    MultiverseCoreApi.get(),
                    MultiversePortalsApi.get()
            );

        } catch (Exception | LinkageError e) {
            throw new RuntimeException("Failed to load Multiverse-[Core/Portals] v5", e);
        }
    }

    @Override
    public void update(String name, Location min, Location max) {
        MVPortal portal = portals.getPortal(name);
        if (portal == null) {
            logger.warning("Unable to find portal: " + name);
            return;
        }

        LoadedMultiverseWorld world = worlds.getLoadedWorld(min.getWorld()).getOrNull();
        if (world == null) {
            logger.warning("Unable to find portal world: " + min.getWorld());
            return;
        }
        portal.setPortalLocation(new PortalLocation(min.toVector(), max.toVector(), world));
        try {
            portals.removePortal(portal.getName(), true);
        } catch (Exception e) {
            logger.log(Level.WARNING, "Unable to remove portal " + portal.getName(), e);
        }
        portals.addPortal(portal);
    }

}
