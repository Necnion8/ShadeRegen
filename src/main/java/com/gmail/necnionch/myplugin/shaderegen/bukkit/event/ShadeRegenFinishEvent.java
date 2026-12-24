package com.gmail.necnionch.myplugin.shaderegen.bukkit.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;

public class ShadeRegenFinishEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final List<String> worldNames;
    private final boolean success;

    public ShadeRegenFinishEvent(List<String> worldNames, boolean success) {
        this.worldNames = Collections.unmodifiableList(worldNames);
        this.success = success;
    }

    public List<String> getWorldNames() {
        return worldNames;
    }

    public boolean isSuccess() {
        return success;
    }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

}