package com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.impl;

import com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.HologramController;
import me.filoghost.holographicdisplays.api.Position;
import me.filoghost.holographicdisplays.plugin.HolographicDisplays;
import me.filoghost.holographicdisplays.plugin.internal.hologram.InternalHologram;
import org.bukkit.Location;

import java.util.logging.Logger;

public class HolographicDisplaysImpl implements HologramController {

    private final Logger logger;
    private final HolographicDisplays hd;

    public HolographicDisplaysImpl(Logger logger, HolographicDisplays hd) {
        this.logger = logger;
        this.hd = hd;
    }

    public static HolographicDisplaysImpl init(Logger logger) throws RuntimeException {
        try {
            Class.forName("me.filoghost.holographicdisplays.plugin.HolographicDisplays");
            return new HolographicDisplaysImpl(logger, HolographicDisplays.getInstance());
        } catch (LinkageError | Exception e) {
            throw new RuntimeException("Failed to hook to HolographicDisplays", e);
        }
    }

    @Override
    public void update(String hologramName, Location location) {
        InternalHologram hologram = hd.getInternalHologramManager().getHologramByName(hologramName);
        if (hologram == null) {
            logger.warning("Unable to find hologram: " + hologramName);
            return;
        }
        hologram.setPosition(Position.of(location));
    }

}
