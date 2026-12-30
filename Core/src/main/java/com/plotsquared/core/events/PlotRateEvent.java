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
import com.plotsquared.core.plot.Rating;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * Called when a player rates, likes or dislikes a plot, before the rating is saved.
 * <p>
 * {@link Result#DENY} prevents the plot from being rated, {@link Result#ACCEPT} and {@link Result#FORCE} don't change anything.
 * The rating can be replaced using {@link #setRating(Rating)}.
 * </p>
 */
public class PlotRateEvent extends PlotEvent implements CancellablePlotEvent {

    private final PlotPlayer<?> rater;
    @Nullable
    private Rating rating;
    private Result eventResult;

    /**
     * PlotRateEvent: Called when a player rates a plot
     *
     * @param rater  The player rating the plot
     * @param rating The rating being given
     * @param plot   The plot being rated
     */
    public PlotRateEvent(PlotPlayer<?> rater, @Nullable Rating rating, Plot plot) {
        super(plot);
        this.rater = rater;
        this.rating = rating;
    }

    /**
     * Get the player rating the plot
     *
     * @return the player rating the plot
     */
    public PlotPlayer<?> getRater() {
        return this.rater;
    }

    /**
     * Get the rating being given
     *
     * @return the rating, or {@code null} if a listener removed it
     */
    public @Nullable Rating getRating() {
        return this.rating;
    }

    /**
     * Set the rating being given
     *
     * @param rating the new rating, or {@code null} to discard it. The player isn't notified in that case
     */
    public void setRating(@Nullable Rating rating) {
        this.rating = rating;
    }

    @Override
    public Result getEventResult() {
        return eventResult;
    }

    @Override
    public void setEventResult(Result e) {
        this.eventResult = e;
    }

}
