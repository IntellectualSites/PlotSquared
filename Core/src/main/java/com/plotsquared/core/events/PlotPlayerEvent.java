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
package com.plotsquared.core.events;

import com.plotsquared.core.player.PlotPlayer;
import com.plotsquared.core.plot.Plot;

/**
 * Base class of the events that involve a {@link PlotPlayer} and a {@link Plot}.
 */
public abstract class PlotPlayerEvent extends PlotEvent {

    private final PlotPlayer<?> plotPlayer;

    /**
     * PlotPlayerEvent: Called when an action involving a player and a plot is performed
     *
     * @param plotPlayer The player involved in the event
     * @param plot       The plot involved in the event
     */
    public PlotPlayerEvent(PlotPlayer<?> plotPlayer, Plot plot) {
        super(plot);
        this.plotPlayer = plotPlayer;
    }

    /**
     * Obtain the player involved in the event
     *
     * @return the player, or {@code null} if a {@link PlotMergeEvent} was not caused by a player
     */
    public PlotPlayer<?> getPlotPlayer() {
        return this.plotPlayer;
    }

}
