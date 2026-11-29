/*
 * PlotSquared, a land and world management plugin for Minecraft.
 * Copyright (C) IntellectualSites <https://intellectualsites.com>
 * Copyright (C) IntellectualSites team and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.plotsquared.bukkit.listener;

import com.plotsquared.bukkit.util.BukkitUtil;
import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.logging.Level;

/**
 * Newer Paper versions (26.3+) fire {@code io.papermc.paper.event.entity.EntityBreakByEntityEvent} instead of
 * {@code HangingBreakByEntityEvent} for block-attached entities that are not {@code Hanging}, e.g. cushions.
 * The event class is not available in the API version PlotSquared compiles against, so the handler is
 * registered reflectively and only when the class exists at runtime.
 */
public final class EntityBreakEventBridge {

    private static final String EVENT_CLASS = "io.papermc.paper.event.entity.EntityBreakByEntityEvent";

    private EntityBreakEventBridge() {
    }

    /**
     * Registers the handler if the running server provides the event.
     *
     * @param plugin   the plugin to register the handler for
     * @param listener the player event listener holding the actual protection logic
     */
    public static void register(Plugin plugin, PlayerEventListener listener) {
        final Class<? extends Event> eventClass;
        final Method getRemover;
        try {
            eventClass = Class.forName(EVENT_CLASS).asSubclass(Event.class);
            getRemover = eventClass.getMethod("getRemover");
        } catch (ReflectiveOperationException | ClassCastException ignored) {
            return; // older server, the event does not exist
        }
        plugin.getServer().getPluginManager().registerEvent(eventClass, listener, EventPriority.HIGHEST, (l, event) -> {
            if (!eventClass.isInstance(event)) {
                return;
            }
            try {
                Entity remover = (Entity) getRemover.invoke(event);
                Entity entity = ((EntityEvent) event).getEntity();
                // Only plot worlds - keep vanilla behaviour everywhere else
                if (BukkitUtil.adapt(entity.getLocation()).getPlotArea() == null) {
                    return;
                }
                if (listener.shouldCancelEntityBreak(remover, entity)) {
                    ((Cancellable) event).setCancelled(true);
                }
            } catch (ReflectiveOperationException e) {
                plugin.getLogger().log(Level.WARNING, "Could not handle " + EVENT_CLASS, e);
            }
        }, plugin, true);
    }

}
