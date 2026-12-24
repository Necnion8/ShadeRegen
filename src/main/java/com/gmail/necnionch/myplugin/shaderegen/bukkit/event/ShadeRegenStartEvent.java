package com.gmail.necnionch.myplugin.shaderegen.bukkit.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;

public class ShadeRegenStartEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final List<String> worldNames;

    public ShadeRegenStartEvent(List<String> worldNames) {
        this.worldNames = Collections.unmodifiableList(worldNames);
    }

    public List<String> getWorldNames() {
        return worldNames;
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