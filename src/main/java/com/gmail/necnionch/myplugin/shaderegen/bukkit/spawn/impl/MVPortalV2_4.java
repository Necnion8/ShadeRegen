package com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.impl;

import com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.PortalController;
import com.onarandombox.MultiverseCore.MultiverseCore;
import com.onarandombox.MultiverseCore.api.MVWorldManager;
import com.onarandombox.MultiverseCore.api.MultiverseWorld;
import com.onarandombox.MultiversePortals.MVPortal;
import com.onarandombox.MultiversePortals.MultiversePortals;
import com.onarandombox.MultiversePortals.PortalLocation;
import com.onarandombox.MultiversePortals.utils.PortalManager;
import org.bukkit.Location;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;
import java.util.logging.Logger;

public class MVPortalV2_4 implements PortalController {

    private final Logger logger;
    private final MVWorldManager worlds;
    private final PortalManager portals;

    public MVPortalV2_4(Logger logger, MVWorldManager worlds, PortalManager portals) {
        this.logger = logger;
        this.worlds = worlds;
        this.portals = portals;
    }

    public static MVPortalV2_4 init(Logger logger) throws RuntimeException {
        try {
            Class.forName("com.onarandombox.MultiverseCore.MultiverseCore");
            Class.forName("com.onarandombox.MultiversePortals.MultiversePortals");
            return new MVPortalV2_4(
                    logger,
                    JavaPlugin.getPlugin(MultiverseCore.class).getMVWorldManager(),
                    JavaPlugin.getPlugin(MultiversePortals.class).getPortalManager()
            );

        } catch (Exception | LinkageError e) {
            throw new RuntimeException("Failed to load Multiverse-[Core/Portals] v2-4", e);
        }
    }

    @Override
    public void update(String name, Location min, Location max) {
        MVPortal portal = portals.getPortal(name);
        if (portal == null) {
            logger.warning("Unable to find portal: " + name);
            return;
        }

        MultiverseWorld world = worlds.getMVWorld(min.getWorld());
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
