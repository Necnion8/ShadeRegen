package com.gmail.necnionch.myplugin.shaderegen.bukkit;

import com.gmail.necnionch.myplugin.shaderegen.bukkit.command.BukkitCommand;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.command.MainCommand;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.config.ShadeRegenConfig;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.event.ShadeRegenFinishEvent;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.event.ShadeRegenStartEvent;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.listener.PlayerEventListener;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.regen.ServerWrapper;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.regen.ShadeGenerator;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.HologramController;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.PortalController;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.ProtectionController;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.SpawnSchematicGenerator;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn.impl.*;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.util.AdHomeHook;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.util.AutorunScheduler;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.util.FileUtil;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.world.WorldManager;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.world.impl.MV2_4_Impl;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.world.impl.MV5_Impl;
import com.google.common.io.ByteStreams;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ShadeRegenPlugin extends JavaPlugin implements Listener {

    private final BukkitCommand.Compat compat = BukkitCommand.compat(this);
    private final ShadeRegenConfig config = new ShadeRegenConfig(this);
    private final ShadeGenerator generator = new ShadeGenerator(getDataFolder(), config.generateServer, getLogger());
    private final AutorunScheduler scheduler = new AutorunScheduler(this, config.autorun, this::onSchedule);
    private WorldManager worldManager;
    private SpawnSchematicGenerator spawnSchematicGenerator;

    @Override
    public void onEnable() {
        compat.init();
        if (!setupMultiverse())
            return;

        if (!getDataFolder().exists()) {
            //noinspection ResultOfMethodCallIgnored
            getDataFolder().mkdirs();
            try {
                copyResourceFile("spawn.schem", Paths.get(getDataFolder().toString(), "spawn.schem"));
            } catch (IOException e) {
                getLogger().warning("Failed to copy spawn.schem: " + e.getMessage());
            }
        }

        config.load();
        spawnSchematicGenerator = createSpawnSchematicGenerator();

        getServer().getPluginManager().registerEvents(new PlayerEventListener(impl), this);
        compat.register(new MainCommand("shaderegen", impl));

        scheduler.queue();
        if (config.pregenTimings.startup()) {
            // サーバーの起動完了を待たずに非同期タスクを開始できないので同期的に実行を開始する
            if (impl.needsPregen())
                impl.startPregen(null);
        }

        if (AdHomeHook.tryHook(this)) {
            getLogger().info("Hooked to AdHome");
        }
    }

    @Override
    public void onDisable() {
        scheduler.cancel();
        compat.close();
        generator.close();
        worldManager = null;
        spawnSchematicGenerator = null;
    }

    private boolean setupMultiverse() {
        worldManager = null;
        try {
            worldManager = MV5_Impl.init();
        } catch (RuntimeException e) {
            try {
                worldManager = MV2_4_Impl.init();
            } catch (RuntimeException ex) {
                getLogger().log(Level.SEVERE, "Failed to hook to Multiverse-Core v2-5 API", e);
                setEnabled(false);
                return false;
            }
        }
        return true;
    }

    public void teleportToSafe(Collection<Player> players, List<String> excludeWorldNames) {
        if (players.isEmpty()) return;

        String worldName = config.getRegenSafeWorld();
        World world = null;
        if (worldName != null && !excludeWorldNames.contains(worldName)) {
            world = getServer().getWorld(worldName);
        }
        if (world == null && !getServer().getWorlds().isEmpty()) {
            world = getServer().getWorlds().get(0);
        }

        if (world == null) {
            getLogger().warning("Unable to find safe world: " + Optional.ofNullable(worldName).orElse("(default)"));
            return;
        }

        Location location = world.getSpawnLocation();
        players.forEach(p -> p.teleport(location));
    }

    private void onSchedule() {
        impl.regenerate();
    }

    private void copyResourceFile(String resourceName, Path path) throws IOException {
        try (InputStream is = Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream(resourceName),
                "No resource file in plugin: " + resourceName);
             OutputStream os = Files.newOutputStream(path)) {
            //noinspection UnstableApiUsage
            ByteStreams.copy(is, os);
        }
    }

    private SpawnSchematicGenerator createSpawnSchematicGenerator() {
        PluginManager mgr = getServer().getPluginManager();
        Logger log = getLogger();

        PortalController portalController = null;
        if (mgr.isPluginEnabled("Multiverse-Portals")) {
            try {
                portalController = MVPortalV5.init(log);
            } catch (RuntimeException e) {
                try {
                    portalController = MVPortalV2_4.init(log);
                } catch (RuntimeException ex) {
                    log.log(Level.WARNING, "Failed to init portal controller", ex);
                }
            }
        }

        ProtectionController protectionController = null;
        if (mgr.isPluginEnabled("WorldGuard")) {
            try {
                protectionController = WorldGuardImpl.init(log);
            } catch (RuntimeException e) {
                log.log(Level.WARNING, "Failed to init protection controller", e);
            }
        }

        HologramController hologramController = null;
        if (mgr.isPluginEnabled("DecentHolograms")) {
            try {
                hologramController = DecentHologramsImpl.init(log);
            } catch (RuntimeException e) {
                log.log(Level.WARNING, "Failed to init hologram controller", e);
            }
        } else if (mgr.isPluginEnabled("HolographicDisplays")) {
            try {
                hologramController = HolographicDisplaysImpl.init(log);
            } catch (RuntimeException e) {
                log.log(Level.WARNING, "Failed to init hologram controller", e);
            }
        }
        return new SpawnSchematicGenerator(
                this, config.spawnSchematic,
                portalController, hologramController, protectionController
        );
    }

    public SpawnSchematicGenerator getSpawnSchematicGenerator() {
        return spawnSchematicGenerator;
    }

    public WorldManager getWorldManager() {
        return worldManager;
    }

    private final ShadeRegen impl = new ShadeRegen() {

        private boolean runningRegen;

        @Override
        public ShadeRegenConfig getConfig() {
            return config;
        }

        @Override
        public ShadeGenerator getGenerator() {
            return generator;
        }

        @Override
        public AutorunScheduler getScheduler() {
            return scheduler;
        }

        public boolean isRunningRegen() {
            return Optional.ofNullable(generator.getServerWrapper()).map(ServerWrapper::isAlive).orElse(false);
        }

        @Override
        public boolean needsPregen() {
            if (config.getRegenName() != null && !generator.getWorldNormalDirectory().exists())
                return true;
            if (config.getRegenNameNether() != null && !generator.getWorldNetherDirectory().exists())
                return true;
            return config.getRegenNameTheEnd() != null && !generator.getWorldTheEndDirectory().exists();
        }

        @Override
        public boolean startPregen(@Nullable ShadeGenerator.ProgressListener listener) {
            try {
                generator.build(listener, true);
            } catch (IOException e) {
                getLogger().log(Level.SEVERE, "Failed to start to regen", e);
                return false;
            }
            return true;
        }

        @Override
        public CompletableFuture<Boolean> startPregenAsync(@Nullable ShadeGenerator.ProgressListener listener) {
            CompletableFuture<Boolean> f = new CompletableFuture<>();
            getServer().getScheduler().runTaskAsynchronously(ShadeRegenPlugin.this, () -> f.complete(startPregen(listener)));
            return f;
        }

        @Override
        public boolean isRunning() {
            return runningRegen;
        }

        @Override
        public CompletableFuture<Boolean> regenerate() {
            if (runningRegen) {
                getLogger().warning("Already running!");
                return CompletableFuture.completedFuture(false);
            }

            String normalName = config.getRegenName();
            String netherName = config.getRegenNameNether();
            String theEndName = config.getRegenNameTheEnd();
            List<String> worldNames = new ArrayList<>();
            if (normalName != null)
                worldNames.add(normalName);
            if (netherName != null)
                worldNames.add(netherName);
            if (theEndName != null)
                worldNames.add(theEndName);
            if (worldNames.isEmpty()) {
                return CompletableFuture.completedFuture(true);
            }

            getLogger().info("Start Regenerating: " + String.join(", ", worldNames));
            runningRegen = true;
            scheduler.cancel();
            Map<String, Object> worldOptions = new HashMap<>();
            getServer().getPluginManager().callEvent(new ShadeRegenStartEvent(worldNames));

            AtomicBoolean fails = new AtomicBoolean(false);
            return CompletableFuture.allOf(
                    // 1. 設定の保存とアンロード
                    worldNames.stream()
                            .map(name -> {
                                World world = getServer().getWorld(name);
                                if (world != null) {
                                    teleportToSafe(world.getPlayers(), worldNames);
                                }

                                Object options = worldManager.getWorldOptions(name);
                                if (options != null) {
                                    worldOptions.put(name, options);
                                }

                                return worldManager.unloadAndRemoveWorld(name).whenComplete((r, err) -> {
                                    if (err != null) {
                                        getLogger().log(Level.SEVERE, "Failed to unload/remove world: " + name, err);
                                        fails.set(true);
                                    } else if (!r) {
                                        getLogger().warning("Failed to unload/remove world: " + name);
                                        fails.set(true);
                                    }
                                });
                            }).toArray(CompletableFuture[]::new))
                    .whenComplete((v, err) -> {
                        if (err != null) {
                            throw new RuntimeException("Failed to unload/remove worlds", err);
                        } else if (fails.get()) {
                            throw new RuntimeException("Failed to unload/remove worlds");
                        }
                    })
                    .thenRunAsync(() -> {
                        // 2. 必要なら生成を非同期開始
                        CompletableFuture<Void> pregenFuture = new CompletableFuture<>();
                        if (needsPregen()) {
                            startPregen(status -> {
                                if (status.isExited()) {
                                    if (ShadeGenerator.Status.ERROR.equals(status)) {
                                        pregenFuture.completeExceptionally(new RuntimeException("Failed to pregen"));
                                    } else {
                                        pregenFuture.complete(null);
                                    }
                                }
                            });
                        } else {
                            pregenFuture.complete(null);
                        }

                        // 3. 古い .old を削除 ＆ 現在のフォルダを .old へ
                        for (String worldName : worldNames) {
                            File old = new File(worldName + ".old");
                            try {
                                FileUtil.deleteDirectory(old.toPath());
                            } catch (IOException e) {
                                getLogger().log(Level.WARNING, "Failed to delete world: " + worldName, e);
                            }

                            if (!new File(worldName).renameTo(old)) {
                                getLogger().warning("Failed to rename world: " + worldName + " to " + old);
                            }
                        }

                        // 4. pregenを待機
                        pregenFuture.join();

                        // 5. 生成済みワールドを定位置に配置
                        if (normalName != null) {
                            File preDir = generator.getWorldNormalDirectory();
                            if (!preDir.renameTo(new File(normalName))) {
                                getLogger().warning("Failed to move world: " + preDir + " to " + normalName);
                                worldNames.remove(normalName);
                            }
                        }
                        if (netherName != null) {
                            File preDir = generator.getWorldNetherDirectory();
                            if (!preDir.renameTo(new File(netherName))) {
                                getLogger().warning("Failed to move world: " + preDir + " to " + netherName);
                                worldNames.remove(netherName);
                            }
                        }
                        if (theEndName != null) {
                            File preDir = generator.getWorldTheEndDirectory();
                            if (!preDir.renameTo(new File(theEndName))) {
                                getLogger().warning("Failed to move world: " + preDir + " to " + theEndName);
                                worldNames.remove(theEndName);
                            }
                        }

                        if (worldNames.isEmpty()) {
                            throw new RuntimeException("Failed to move worlds");
                        }

                    }, asyncExecutor)

                    .thenComposeAsync(v -> {
                        // 6. ロード
                        return CompletableFuture.allOf(worldNames.stream().map(worldName -> {
                            World.Environment environment;
                            if (worldName.equals(netherName)) {
                                environment = World.Environment.NETHER;
                            } else if (worldName.equals(theEndName)) {
                                environment = World.Environment.THE_END;
                            } else {
                                environment = World.Environment.NORMAL;
                            }
                            return worldManager.importAndLoadWorld(worldName, environment).whenComplete((r, err) -> {
                                if (err != null) {
                                    getLogger().log(Level.SEVERE, "Failed to load world: " + worldName, err);
                                } else if (!r) {
                                    getLogger().warning("Failed to load world: " + worldName);
                                } else {
                                    Object option = worldOptions.get(worldName);
                                    if (option != null) {
                                        worldManager.applyWorldOptions(worldName, option);
                                    }
                                }
                            });
                        }).toArray(CompletableFuture[]::new));

                    }, normalExecutor)

                    .handleAsync((v, err) -> {
                        runningRegen = false;

                        if (spawnSchematicGenerator != null && config.getRegenName() != null && worldNames.contains(config.getRegenName())) {
                            World world = getServer().getWorld(config.getRegenName());
                            if (world != null) {
                                try {
                                    spawnSchematicGenerator.generate(world, worldManager);
                                } catch (Exception e) {
                                    getLogger().log(Level.WARNING, "Exception in generate spawn schematic", e);
                                }
                            }
                        }

                        scheduler.queue();

                        if (err != null) {
                            getLogger().log(Level.SEVERE, "Failed to regenerate", err);
                            getServer().getPluginManager().callEvent(new ShadeRegenFinishEvent(worldNames, false));
                            return false;
                        }

                        if (config.pregenTimings.worldRegen()) {
                            startPregenAsync(null);
                        }

                        getServer().getPluginManager().callEvent(new ShadeRegenFinishEvent(worldNames, false));
                        return true;
                    }, normalExecutor);
        }
    };

    public ShadeRegen getImpl() {
        return impl;
    }

    private final Executor normalExecutor = task -> getServer().getScheduler().runTask(ShadeRegenPlugin.this, task);
    private final Executor asyncExecutor = task -> getServer().getScheduler().runTaskAsynchronously(ShadeRegenPlugin.this, task);

}
