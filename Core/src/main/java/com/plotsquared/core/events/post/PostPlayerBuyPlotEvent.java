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
package com.plotsquared.core.events.post;

import com.plotsquared.core.events.PlotPlayerEvent;
import com.plotsquared.core.player.OfflinePlotPlayer;
import com.plotsquared.core.player.PlotPlayer;
import com.plotsquared.core.plot.Plot;
import org.checkerframework.checker.index.qual.NonNegative;

/**
 * Called after a player has successfully bought a plot.
 *
 * @see com.plotsquared.core.events.PlayerBuyPlotEvent
 * @since 7.3.2
 */
public class PostPlayerBuyPlotEvent extends PlotPlayerEvent {

    private final OfflinePlotPlayer previousOwner;
    private final double price;

    public PostPlayerBuyPlotEvent(
            final PlotPlayer<?> plotPlayer, final OfflinePlotPlayer previousOwner, final Plot plot,
            @NonNegative final double price
    ) {
        super(plotPlayer, plot);
        this.previousOwner = previousOwner;
        this.price = price;
    }

    /**
     * The previous owner of the bought plot.
     *
     * @return the previous owner.
     */
    public OfflinePlotPlayer previousOwner() {
        return previousOwner;
    }

    /**
     * Returns the price after potential modifications by {@link com.plotsquared.core.events.PlayerBuyPlotEvent}.
     *
     * @return the price the player had to pay to buy the plot.
     */
    public double price() {
        return price;
    }

}
