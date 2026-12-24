package com.gmail.necnionch.myplugin.shaderegen.bukkit.config;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.logging.Logger;

public class SpawnSchematicConfig {

    private final Supplier<ConfigurationSection> config;
    private final Protection protection = new Protection();
    private final Map<Material, Portal> portals = new HashMap<>();
    private Material spawnPositionBlock;

    public SpawnSchematicConfig(Supplier<ConfigurationSection> config) {
        this.config = config;
    }

    public void onLoaded(Logger log) {
        portals.clear();
        String spawnPositionBlockName = config.get().getString("spawn-position-block", "beacon");
        if (spawnPositionBlockName != null) {
            spawnPositionBlock = Material.matchMaterial(spawnPositionBlockName);
            if (spawnPositionBlock == null) {
                log.warning("Unknown material: " + spawnPositionBlockName);
            }
        }
        if (spawnPositionBlock == null)
            spawnPositionBlock = Material.BEACON;

        ConfigurationSection portalsSection = config.get().getConfigurationSection("portals");
        if (portalsSection != null) {
            for (String materialName : portalsSection.getKeys(false)) {
                Material material = Material.matchMaterial(materialName);
                if (material == null) {
                    log.warning("Unknown material: " + materialName);
                    continue;
                }

                String name = portalsSection.getString(materialName + ".name");
                double offsetY = portalsSection.getDouble(materialName + ".hologram-offset-y", 1.5d);
                List<String> holograms = portalsSection.getStringList(materialName + ".holograms");
                portals.put(material, new Portal(material, name, offsetY, holograms));
            }
        }
    }

    public boolean isEnabled() {
        return config.get().getBoolean("enabled", true);
    }

    public String getSchematicFile() {
        return config.get().getString("file", "spawn.schem");
    }

    public Material getSpawnPositionBlock() {
        return spawnPositionBlock;
    }

    public Protection getProtection() {
        return protection;
    }

    public Map<Material, Portal> portals() {
        return portals;
    }


    public class Protection {

        private ConfigurationSection get() {
            return config.get().getConfigurationSection("protection");
        }

        public boolean isEnabled() {
            return get().getBoolean("enabled", true);
        }

        public String getRegionName() {
            return get().getString("region-name", "spawn");
        }

        public boolean getExpandVert() {
            return get().getBoolean("expand-vert", true);
        }
    }

    public static class Portal {

        private final Material material;
        private final String name;
        private final double hologramOffsetY;
        private final List<String> hologramNames;

        public Portal(Material material, String name, double hologramOffsetY, List<String> hologramNames) {
            this.material = material;
            this.name = name;
            this.hologramOffsetY = hologramOffsetY;
            this.hologramNames = hologramNames;
        }

        public Material getMaterial() {
            return material;
        }

        public String getName() {
            return name;
        }

        public double getHologramOffsetY() {
            return hologramOffsetY;
        }

        public List<String> hologramNames() {
            return hologramNames;
        }

    }

}
