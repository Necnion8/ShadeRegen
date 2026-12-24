package com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.impl;

import com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.HologramController;
import eu.decentsoftware.holograms.api.DHAPI;
import eu.decentsoftware.holograms.api.holograms.Hologram;
import org.bukkit.Location;

import java.util.logging.Logger;

public class DecentHologramsImpl implements HologramController {

    private final Logger logger;

    public DecentHologramsImpl(Logger logger) {
        this.logger = logger;
    }

    public static DecentHologramsImpl init(Logger logger) throws RuntimeException {
        try {
            Class.forName("eu.decentsoftware.holograms.api.DHAPI");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("Failed to hook to DecentHolograms", e);
        }
        return new DecentHologramsImpl(logger);
    }

    @Override
    public void update(String hologramName, Location location) {
        Hologram hologram = DHAPI.getHologram(hologramName);
        if (hologram == null) {
            logger.warning("Unable to find hologram: " + hologramName);
            return;
        }
        hologram.setLocation(location);
        hologram.realignLines();
        hologram.save();
    }

}
