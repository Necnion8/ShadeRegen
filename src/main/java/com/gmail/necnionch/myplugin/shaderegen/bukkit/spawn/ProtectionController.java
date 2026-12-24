package com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn;

import org.bukkit.Location;

public interface ProtectionController {

    void update(String regionName, Location min, Location max);

}
