package com.gmail.necnionch.myplugin.shaderegen.bukkit.util;

import com.gmail.necnionch.myplugin.adhome.bukkit.AdHomeAPI;
import com.gmail.necnionch.myplugin.adhome.bukkit.AdHomePlugin;
import com.gmail.necnionch.myplugin.adhome.bukkit.MyHome;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.event.ShadeRegenFinishEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;
import java.util.logging.Level;

public class AdHomeHook {

    private AdHomeHook() {}

    public static boolean tryHook(JavaPlugin plugin) {
        PluginManager mgr = plugin.getServer().getPluginManager();
        if (!mgr.isPluginEnabled("AdHome")) return false;

        Object api;
        try {
            api = JavaPlugin.getPlugin(AdHomePlugin.class).getAdHomeApi();
        } catch (Exception | LinkageError e) {
            plugin.getLogger().log(Level.WARNING, "Failed to hook to AdHomeAPI", e);
            return false;
        }

        @SuppressWarnings("CastCanBeRemovedNarrowingVariableType")
        AdHomeAPI homes = (AdHomeAPI) api;
        mgr.registerEvents(new Listener() {
            @EventHandler
            public void onRegen(ShadeRegenFinishEvent event) {
                for (UUID user : homes.getUsers()) {
                    for (MyHome home : homes.getAllHomes(user)) {
                        for (String worldName : event.getWorldNames()) {
                            if (worldName.equals(home.getWorldName()))
                                homes.deleteHome(user, home);
                        }
                    }
                }
            }
        }, plugin);
        return true;
    }

}
