package com.gmail.necnionch.myplugin.shaderegen.bukkit.world;

import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

public interface WorldManager {

    /**
     * 指定されたワールドをアンロードして、設定から削除します
     * @return 削除できたか、既に削除されているなら true を返す
     */
    CompletableFuture<Boolean> unloadAndRemoveWorld(String worldName);

    /**
     * 指定されたワールドをロードします
     * @return ワールドをロードできたら true を返す
     */
    CompletableFuture<Boolean> importAndLoadWorld(String worldName, World.Environment environment);

    /**
     * 指定されたワールドのスポーン地点を返します
     */
    @Nullable Location getSpawnLocation(String worldName);

    /**
     * 指定されたワールドのスポーン地点を設定します
     * @return 正常に変更できたら true を返す
     */
    boolean setSpawnLocation(String worldName, Location location);


    @Nullable Object getWorldOptions(String worldName);

    boolean applyWorldOptions(String worldName, Object optionsData);

}
