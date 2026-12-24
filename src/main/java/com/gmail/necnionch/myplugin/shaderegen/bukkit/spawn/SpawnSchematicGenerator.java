package com.gmail.necnionch.myplugin.shaderegen.bukkit.spawn;

import com.gmail.necnionch.myplugin.shaderegen.bukkit.config.SpawnSchematicConfig;
import com.gmail.necnionch.myplugin.shaderegen.bukkit.world.WorldManager;
import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardReader;
import com.sk89q.worldedit.function.operation.Operation;
import com.sk89q.worldedit.function.operation.Operations;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.session.ClipboardHolder;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SpawnSchematicGenerator {

    private final JavaPlugin plugin;
    private final SpawnSchematicConfig config;

    private final @Nullable PortalController portalController;
    private final @Nullable HologramController hologramController;
    private final @Nullable ProtectionController protectionController;

    private final Logger log;

    public SpawnSchematicGenerator(
            JavaPlugin plugin,
            SpawnSchematicConfig config,
            @Nullable PortalController portalController,
            @Nullable HologramController hologramController,
            @Nullable ProtectionController protectionController
    ) {
        this.plugin = plugin;
        this.config = config;
        this.portalController = portalController;
        this.hologramController = hologramController;
        this.protectionController = protectionController;
        this.log = plugin.getLogger();
    }

    /**
     * Schematicを読み込み、ワールドへ配置して
     * スポーン地点・ポータル・ホログラム・保護領域を再構築する。
     * <p>
     * Bukkit / WorldEdit のワールド操作を行うため、
     * メインスレッドから呼び出すこと。
     *
     * @return 処理が実行された場合 true
     */
    public boolean generate(World world, WorldManager worldManager) throws Exception {
        return generate(world, worldManager, world.getSpawnLocation());
    }

    /**
     * Schematicを読み込み、ワールドへ配置して
     * スポーン地点・ポータル・ホログラム・保護領域を再構築する。
     * <p>
     * Bukkit / WorldEdit のワールド操作を行うため、
     * メインスレッドから呼び出すこと。
     *
     * @return 処理が実行された場合 true
     */
    public boolean generate(World world, WorldManager worldManager, Location location) throws Exception {
        if (!config.isEnabled())
            return false;

        if (!org.bukkit.Bukkit.isPrimaryThread()) {
            throw new IllegalStateException(
                    "SpawnSchematicGenerator must run on the main thread."
            );
        }

        File file = new File(plugin.getDataFolder(), config.getSchematicFile());
        if (!file.isFile())
            throw new IOException("Schematic file not found: " + file.getAbsolutePath());

        log.info("Loading spawn schematic: " + file.getName());

        Clipboard clipboard = loadClipboard(file);
        BlockVector3 spawnMarker = findFirst(clipboard, config.getSpawnPositionBlock());

        if (spawnMarker == null) {
            throw new IllegalStateException(
                    "Spawn position material not found: " + config.getSpawnPositionBlock()
            );
        }

        Location worldSpawn = location.clone();
        int spawnY = findSafeSpawnY(world, worldSpawn.getBlockX(), worldSpawn.getBlockZ());
        worldSpawn.setY(spawnY);

        BlockVector3 worldSpawnPoint = BukkitAdapter.asBlockVector(worldSpawn);
        BlockVector3 offset = worldSpawnPoint.subtract(spawnMarker);
        BlockVector3 pasteOrigin = clipboard.getOrigin().add(offset);

        log.info("Pasting spawn schematic.");
        paste(world, clipboard, pasteOrigin);
        replaceMaterial(world, clipboard, config.getSpawnPositionBlock(), Material.AIR, offset);

        world.setSpawnLocation(worldSpawn);
        worldManager.setSpawnLocation(world.getName(), worldSpawn);

        // ポータルの再構築
        for (Map.Entry<Material, SpawnSchematicConfig.Portal> entry : config.portals().entrySet()) {
            Material material = entry.getKey();
            SpawnSchematicConfig.Portal portal = entry.getValue();

            Bounds bounds = findBounds(clipboard, material);
            if (bounds == null) {
                log.warning("Portal material not found: " + material);
                continue;
            }

            replaceMaterial(world, clipboard, material, Material.AIR, offset);

            Location min = toLocation(world, bounds.min, offset);
            Location max = toLocation(world, bounds.max, offset);

            log.info("Updating portal: " + portal.getName() + " (" + material + ")");

            if (portalController != null)
                try {
                    portalController.update(portal.getName(), min, max);
                } catch (Exception e) {
                    log.log(Level.WARNING, "Exception in update portal: " + portal.getName(), e);
                }

            // ポータル範囲内で最も低いAIRブロックを検索
            BlockVector3 lowestAir = findLowestAir(clipboard, bounds, material);
            if (lowestAir == null) {
                log.warning("No AIR block found inside portal bounds: " + portal.getName());
                continue;
            }

            double centerX = (bounds.min.getX() + bounds.max.getX() + 1) / 2.0;
            double centerZ = (bounds.min.getZ() + bounds.max.getZ() + 1) / 2.0;
            double hologramY = lowestAir.getY() + portal.getHologramOffsetY();

            Location hologramLocation = new Location(
                    world,
                    centerX + offset.getX(),
                    hologramY + offset.getY(),
                    centerZ + offset.getZ()
            );

            if (hologramController != null) {
                for (String hologramName : portal.hologramNames()) {
                    try {
                        hologramController.update(hologramName, hologramLocation.clone());
                    } catch (Exception e) {
                        log.log(Level.WARNING, "Exception in update hologram: " + hologramName, e);
                    }
                }
            }
        }

        // Schematic全体の保護領域を再構築
        if (config.getProtection().isEnabled() && protectionController != null) {
            Bounds schematicBounds = new Bounds(
                    clipboard.getRegion().getMinimumPoint(),
                    clipboard.getRegion().getMaximumPoint()
            );

            Location min = toLocation(world, schematicBounds.min, offset);
            Location max = toLocation(world, schematicBounds.max, offset);

            if (config.getProtection().getExpandVert()) {
                min.setY(getWorldMinHeight(world));
                max.setY(world.getMaxHeight() - 1);
            }

            try {
                protectionController.update(config.getProtection().getRegionName(), min, max);
            } catch (Exception e) {
                log.log(Level.WARNING, "Exception in update protection region: " + config.getProtection().getRegionName(), e);
            }
        }

        log.info("Spawn schematic generation completed.");
        return true;
    }

    /**
     * Schematicファイルを読み込む。
     */
    private Clipboard loadClipboard(File file) throws IOException {
        ClipboardFormat format = ClipboardFormats.findByFile(file);
        if (format == null)
            throw new IOException("Unsupported schematic format: " + file.getName());

        try (InputStream input = new FileInputStream(file);
             ClipboardReader reader = format.getReader(input)) {
            return reader.read();
        }
    }

    /**
     * Schematicをワールドに配置する。
     */
    private void paste(World world, Clipboard clipboard, BlockVector3 pasteOrigin) throws Exception {
        try (EditSession editSession = WorldEdit.getInstance()
                .newEditSession(BukkitAdapter.adapt(world))) {

            Operation operation = new ClipboardHolder(clipboard)
                    .createPaste(editSession)
                    .to(pasteOrigin)
                    .ignoreAirBlocks(false)
                    .build();

            Operations.complete(operation);
        }
    }

    /**
     * Schematic内の指定Materialをワールド上で置換する。
     */
    private void replaceMaterial(World world, Clipboard clipboard, Material target, Material replacement, BlockVector3 offset) {
        for (BlockVector3 point : clipboard.getRegion()) {
            Material material = BukkitAdapter.adapt(clipboard.getBlock(point).getBlockType());

            if (material != target)
                continue;

            BlockVector3 worldPoint = point.add(offset);
            world.getBlockAt(
                    worldPoint.getX(),
                    worldPoint.getY(),
                    worldPoint.getZ()
            ).setType(replacement, false);
        }
    }

    /**
     * 指定Materialの最初のブロックを検索する。
     */
    private BlockVector3 findFirst(Clipboard clipboard, Material material) {
        for (BlockVector3 point : clipboard.getRegion()) {
            if (BukkitAdapter.adapt(clipboard.getBlock(point).getBlockType()) == material)
                return point;
        }

        return null;
    }

    /**
     * 指定Material全体の最小・最大座標を検索する。
     * 離れた場所に存在する同一Materialも1つの範囲にまとめる。
     */
    private Bounds findBounds(Clipboard clipboard, Material material) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        boolean found = false;

        for (BlockVector3 point : clipboard.getRegion()) {
            if (BukkitAdapter.adapt(clipboard.getBlock(point).getBlockType()) != material)
                continue;

            found = true;
            minX = Math.min(minX, point.getX());
            minY = Math.min(minY, point.getY());
            minZ = Math.min(minZ, point.getZ());
            maxX = Math.max(maxX, point.getX());
            maxY = Math.max(maxY, point.getY());
            maxZ = Math.max(maxZ, point.getZ());
        }

        if (!found)
            return null;

        return new Bounds(
                BlockVector3.at(minX, minY, minZ),
                BlockVector3.at(maxX, maxY, maxZ)
        );
    }

    /**
     * ポータル範囲内で最も低いYにあるAIRブロックを検索する。
     */
    private BlockVector3 findLowestAir(Clipboard clipboard, Bounds bounds, Material extra) {
        for (int y = bounds.min.getY(); y <= bounds.max.getY(); y++) {
            for (int x = bounds.min.getX(); x <= bounds.max.getX(); x++) {
                for (int z = bounds.min.getZ(); z <= bounds.max.getZ(); z++) {
                    BlockVector3 point = BlockVector3.at(x, y, z);
                    Material material = BukkitAdapter.adapt(clipboard.getBlock(point).getBlockType());

                    if (material == Material.AIR || material == Material.CAVE_AIR || material == Material.VOID_AIR || material == extra)
                        return point;
                }
            }
        }

        return null;
    }

    private int findSafeSpawnY(World world, int x, int z) {
        int minY = getWorldMinHeight(world);
        int maxY = world.getMaxHeight() - 1;

        boolean liquidAbove = false;
        int highestLiquidY = Integer.MIN_VALUE;

        for (int y = maxY; y >= minY; y--) {
            Block block = world.getBlockAt(x, y, z);
            Material material = block.getType();

            // 水・溶岩の位置を記録
            if (block.isLiquid()) {
                liquidAbove = true;

                if (highestLiquidY == Integer.MIN_VALUE)
                    highestLiquidY = y;

                continue;
            }

            if (!isSuitableGround(material))
                continue;

            // 上方に液体が存在する地表は採用しない
            if (liquidAbove)
                continue;

            return y + 1;
        }

        // 陸地がなければ水面より上に配置
        if (highestLiquidY != Integer.MIN_VALUE) {
            log.warning("No suitable land found. Using water surface height.");
            return highestLiquidY + 1;
        }

        log.warning("No suitable ground found. Using current world spawn height.");
        return world.getSpawnLocation().getBlockY();
    }

    /**
     * 地表として使用できるブロックか判定する。
     */
    private boolean isSuitableGround(Material material) {
        if (!material.isSolid())
            return false;

        if (Tag.LEAVES.isTagged(material))
            return false;

        return true;
    }

    /**
     * Schematic座標をワールド座標へ変換する。
     * 最大座標はブロック単位の包含座標。
     */
    private Location toLocation(World world, BlockVector3 point, BlockVector3 offset) {
        return new Location(
                world,
                point.getX() + offset.getX(),
                point.getY() + offset.getY(),
                point.getZ() + offset.getZ()
        );
    }

    /**
     * World#getMinHeight() はSpigot 1.17以降のAPI。
     * 1.13互換のためリフレクションで取得する。
     */
    private int getWorldMinHeight(World world) {
        try {
            Method method = World.class.getMethod("getMinHeight");
            return (Integer) method.invoke(world);
        } catch (ReflectiveOperationException ignored) {
            return 0;
        }
    }

    private static class Bounds {
        private final BlockVector3 min;
        private final BlockVector3 max;

        private Bounds(BlockVector3 min, BlockVector3 max) {
            this.min = min;
            this.max = max;
        }
    }
}
