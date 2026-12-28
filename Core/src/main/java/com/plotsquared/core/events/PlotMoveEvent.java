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
import com.plotsquared.core.plot.PlotId;
import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.Objects;

/**
 * Called when a {@link PlotPlayer} attempts to move a {@link Plot} to another {@link Plot}.
 *
 * <br>
 * <ul>
 * <li>{@link #getPlotPlayer()} is the initiator of the move action (most likely the command executor)</li>
 * <li>{@link #getPlot()} is the plot to be moved</li>
 * <li>{@link #destination()} is the plot, where the plot will be moved to.</li>
 * </ul>
 * <p>
 * {@code /plot condense} calls this event for every plot it moves. Merged plots only call it once, for their base plot. The
 * plot is skipped if the event is cancelled, or if it doesn't fit into the new destination or the radius of the task.
 * </p>
 *
 * @see com.plotsquared.core.command.Move
 * @see com.plotsquared.core.command.Condense
 * @see com.plotsquared.core.events.post.PostPlotMoveEvent
 * @since 7.7.0
 */
public class PlotMoveEvent extends PlotPlayerEvent implements CancellablePlotEvent {

    private Plot destination;
    private boolean sendErrorMessage = true;
    private Result result = Result.ACCEPT;

    public PlotMoveEvent(final PlotPlayer<?> initiator, final Plot plot, final Plot destination) {
        super(initiator, plot);
        this.destination = destination;
    }

    /**
     * Set the new {@link Plot} to where the plot should be moved to.
     *
     * @param destination The plot representing the new location.
     * @since 7.7.0
     */
    public void setDestination(@NonNull final Plot destination) {
        this.destination = Objects.requireNonNull(destination);
    }

    /**
     * Set the new destination based off their X and Y coordinates. Calls {@link #setDestination(Plot)} while using the
     * {@link com.plotsquared.core.plot.PlotArea} provided by the current {@link #destination()}.
     * <p>
     * <b>Note:</b> the coordinates are not minecraft world coordinates, but the underlying {@link PlotId}s coordinates.
     *
     * @param x The X coordinate of the {@link PlotId}
     * @param y The Y coordinate of the {@link PlotId}
     * @throws IllegalArgumentException if there is no plot with the given coordinates in the area, e.g. because it is out of bounds
     * @since 7.7.0
     */
    public void setDestination(final int x, final int y) {
        final PlotId id = PlotId.of(x, y);
        final Plot plot = Objects.requireNonNull(this.destination.getArea()).getPlot(id);
        if (plot == null) {
            throw new IllegalArgumentException("No plot with id " + id + " in area " + this.destination.getArea());
        }
        this.setDestination(plot);
    }

    /**
     * Set whether to send a generic message to the user ({@code Move was cancelled by an external plugin}). If set to {@code
     * false}, make sure to send a message to the player yourself to avoid confusion.
     *
     * @param sendErrorMessage {@code true} if PlotSquared should send a generic error message to the player.
     * @since 7.7.0
     */
    public void setSendErrorMessage(final boolean sendErrorMessage) {
        this.sendErrorMessage = sendErrorMessage;
    }

    /**
     * @return The destination for the plot to be moved to.
     * @since 7.7.0
     */
    public Plot destination() {
        return destination;
    }

    /**
     * @return {@code true} if PlotSquared should send a generic error message to the player.
     * @since 7.7.0
     */
    public boolean sendErrorMessage() {
        return sendErrorMessage;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Result getEventResult() {
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setEventResult(Result eventResult) {
        this.result = Objects.requireNonNull(eventResult);
    }

}
