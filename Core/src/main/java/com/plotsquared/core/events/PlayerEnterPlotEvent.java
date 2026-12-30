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
 * Called when a player enters a plot, regardless of whether the plot is claimed.
 * <p>
 * This event can't be cancelled. It isn't fired for players who can't enter the plot because they are denied from it. It is
 * also fired for the players inside a plot if the plot is unclaimed or its flags change, after a {@link PlayerLeavePlotEvent}.
 * </p>
 *
 * @see PlayerLeavePlotEvent
 */
public class PlayerEnterPlotEvent extends PlotPlayerEvent {

    /**
     * PlayerEnterPlotEvent: Called when a player enters a plot
     *
     * @param player Player that entered the plot
     * @param plot   Plot that was entered
     */
    public PlayerEnterPlotEvent(PlotPlayer<?> player, Plot plot) {
        super(player, plot);
    }

}
