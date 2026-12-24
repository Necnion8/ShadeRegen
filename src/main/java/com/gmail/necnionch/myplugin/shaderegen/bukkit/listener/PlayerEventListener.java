package com.gmail.necnionch.myplugin.shaderegen.bukkit.listener;

import com.gmail.necnionch.myplugin.shaderegen.bukkit.ShadeRegen;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.ShadeRegenPlugin;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Collections;
import java.util.UUID;

public class PlayerEventListener implements Listener {

    private static final boolean HAS_PDC;

    static {
        boolean hasPdc = true;
        try {
            Class.forName("org.bukkit.persistence.PersistentDataContainer");
        } catch (ClassNotFoundException e) {
            hasPdc = false;
        }
        HAS_PDC = hasPdc;
    }

    private final ShadeRegenPlugin plugin = ShadeRegenPlugin.getPlugin(ShadeRegenPlugin.class);
    private final NamespacedKey PDC_LAST_WORLD_NAME_KEY = new NamespacedKey(plugin, "last_world_name");
    private final NamespacedKey PDC_LAST_WORLD_UID_KEY = new NamespacedKey(plugin, "last_world_uid");
    private final ShadeRegen regen;

    public PlayerEventListener(ShadeRegen regen) {
        this.regen = regen;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        if (!HAS_PDC) return;

        Player player = event.getPlayer();
        PersistentDataContainer pdc = player.getPersistentDataContainer();

        String lastName = pdc.get(PDC_LAST_WORLD_NAME_KEY, PersistentDataType.STRING);
        String lastUid = pdc.get(PDC_LAST_WORLD_UID_KEY, PersistentDataType.STRING);
        if (lastName == null || lastUid == null) return;

        if (lastName.equals(regen.getConfig().getRegenName()) || lastName.equals(regen.getConfig().getRegenNameNether()) || lastName.equals(regen.getConfig().getRegenNameTheEnd())) {
            if (plugin.getServer().getWorld(UUID.fromString(lastUid)) == null) {
                plugin.teleportToSafe(Collections.singleton(player), Collections.emptyList());
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        if (regen.getConfig().pregenTimings.playerEmpty() && Bukkit.getOnlinePlayers().size() <= 1) {
            if (regen.needsPregen())
                regen.startPregenAsync(null);
        }

        if (!HAS_PDC) return;
        Player player = event.getPlayer();
        World world = player.getWorld();
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        pdc.set(PDC_LAST_WORLD_NAME_KEY, PersistentDataType.STRING, world.getName());
        pdc.set(PDC_LAST_WORLD_UID_KEY, PersistentDataType.STRING, world.getUID().toString());
    }

}
