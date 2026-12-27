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
package com.plotsquared.core.command;

import com.google.inject.Inject;
import com.plotsquared.core.configuration.caption.TranslatableCaption;
import com.plotsquared.core.player.PlotPlayer;
import com.plotsquared.core.plot.Plot;
import com.plotsquared.core.plot.PlotArea;
import com.plotsquared.core.plot.PlotId;
import com.plotsquared.core.plot.world.PlotAreaManager;
import com.plotsquared.core.util.ComponentHelper;
import com.plotsquared.core.util.MathMan;
import com.plotsquared.core.util.WorldUtil;
import com.plotsquared.core.util.task.TaskManager;
import com.plotsquared.core.util.task.TaskTime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@CommandDeclaration(command = "condense",
        permission = "plots.admin",
        usage = "/plot condense <area> <start|stop|info> [radius]",
        category = CommandCategory.ADMINISTRATION,
        requiredType = RequiredType.CONSOLE)
public class Condense extends SubCommand {

    private static final Logger LOGGER = LogManager.getLogger("PlotSquared/" + Condense.class.getSimpleName());

    public static boolean TASK = false;
    private static boolean stopRequested = false;

    private final PlotAreaManager plotAreaManager;
    private final WorldUtil worldUtil;

    @Inject
    public Condense(
            final @NonNull PlotAreaManager plotAreaManager,
            final @NonNull WorldUtil worldUtil
    ) {
        this.plotAreaManager = plotAreaManager;
        this.worldUtil = worldUtil;
    }

    @Override
    public boolean onCommand(final PlotPlayer<?> player, String[] args) {
        if (args.length != 2 && args.length != 3) {
            player.sendMessage(
                    TranslatableCaption.of("commandconfig.command_syntax"),
                    TagResolver.resolver("value", Tag.selfClosingInserting(ComponentHelper.suggestCommand(
                            "/plot condense <area> <start | stop | info> [radius]"
                    )))
            );
            return false;
        }
        PlotArea area = this.plotAreaManager.getPlotAreaByString(args[0]);
        if (area == null || !this.worldUtil.isWorld(area.getWorldName())) {
            player.sendMessage(TranslatableCaption.of("condense.invalid_area"));
            return false;
        }
        switch (args[1].toLowerCase()) {
            case "start" -> {
                if (args.length == 2) {
                    player.sendMessage(
                            TranslatableCaption.of("commandconfig.command_syntax"),
                            TagResolver.resolver(
                                    "value",
                                    Tag.selfClosingInserting(ComponentHelper.suggestCommand("/plot condense " + area + " start <radius>"))
                            )
                    );
                    return false;
                }
                if (Condense.TASK) {
                    player.sendMessage(TranslatableCaption.of("condense.task_already_started"));
                    return false;
                }
                if (!MathMan.isInteger(args[2])) {
                    player.sendMessage(TranslatableCaption.of("condense.invalid_radius"));
                    return false;
                }
                int radius = Integer.parseInt(args[2]);

                if (radius < getMinimumRadius(area)) {
                    player.sendMessage(TranslatableCaption.of("condense.radius_too_small"));
                    return false;
                }
                final Deque<PlotId> toMove = new ArrayDeque<>(getPlotsToMove(area, radius));
                if (toMove.isEmpty()) {
                    player.sendMessage(TranslatableCaption.of("condense.no_plots_to_move"));
                    return false;
                }
                player.sendMessage(TranslatableCaption.of("condense.task_started"));
                Condense.TASK = true;
                Condense.stopRequested = false;
                TaskManager.runTask(() -> moveNext(player, area, radius, toMove));
                return true;
            }
            case "stop" -> {
                if (!Condense.TASK) {
                    player.sendMessage(TranslatableCaption.of("condense.task_stopped"));
                    return false;
                }
                // The current move can't be interrupted. Another task must not start before it's done
                Condense.stopRequested = true;
                player.sendMessage(TranslatableCaption.of("condense.task_stopping"));
                return true;
            }
            case "info" -> {
                if (args.length == 2) {
                    player.sendMessage(
                            TranslatableCaption.of("commandconfig.command_syntax"),
                            TagResolver.resolver(
                                    "value",
                                    Tag.selfClosingInserting(ComponentHelper.suggestCommand("/plot condense " + area + " info <radius>"))
                            )
                    );
                    return false;
                }
                if (!MathMan.isInteger(args[2])) {
                    player.sendMessage(TranslatableCaption.of("condense.invalid_radius"));
                    return false;
                }
                int radius = Integer.parseInt(args[2]);
                int minimumRadius = getMinimumRadius(area);
                if (radius < minimumRadius) {
                    player.sendMessage(TranslatableCaption.of("condense.radius_too_small"));
                    return false;
                }
                int maxMove = getPlotsToMove(area, minimumRadius).size();
                int userMove = getPlotsToMove(area, radius).size();
                player.sendMessage(TranslatableCaption.of("condense.default_eval"));
                player.sendMessage(
                        TranslatableCaption.of("condense.minimum_radius"),
                        TagResolver.resolver("minimum_radius", Tag.inserting(Component.text(minimumRadius)))
                );
                player.sendMessage(
                        TranslatableCaption.of("condense.maximum_moved"),
                        TagResolver.resolver("maximum_moves", Tag.inserting(Component.text(maxMove)))
                );
                player.sendMessage(TranslatableCaption.of("condense.input_eval"));
                player.sendMessage(
                        TranslatableCaption.of("condense.input_radius"),
                        TagResolver.resolver("radius", Tag.inserting(Component.text(radius)))
                );
                player.sendMessage(
                        TranslatableCaption.of("condense.estimated_moves"),
                        TagResolver.resolver("user_move", Tag.inserting(Component.text(userMove)))
                );
                player.sendMessage(TranslatableCaption.of("condense.eta"));
                player.sendMessage(TranslatableCaption.of("condense.radius_measured"));
                return true;
            }
        }
        player.sendMessage(
                TranslatableCaption.of("commandconfig.command_syntax"),
                TagResolver.resolver(
                        "value",
                        Tag.selfClosingInserting(ComponentHelper.suggestCommand("/plot condense " + area.getWorldName() + " <start | stop | info> [radius]"))
                )
        );
        return false;
    }

    /**
     * Moves the next plot and continues with the remaining ones when done. Has to be called on the main thread.
     *
     * @param player player to inform about the progress
     * @param area   area to condense
     * @param radius radius to move the plots into
     * @param toMove ids of the base plots left to move
     * @since TODO
     */
    private void moveNext(final PlotPlayer<?> player, final PlotArea area, final int radius, final Deque<PlotId> toMove) {
        while (!Condense.stopRequested && !toMove.isEmpty()) {
            final PlotId originId = toMove.poll();
            final Plot origin = area.getOwnedPlotAbs(originId);
            // The plot may have been deleted or merged since the task was started
            if (origin == null || !origin.isBasePlot()) {
                continue;
            }
            final PlotId targetId = origin.getRunning() == 0 ? findTarget(origin, radius) : null;
            if (targetId == null) {
                player.sendMessage(
                        TranslatableCaption.of("condense.skipping"),
                        TagResolver.resolver("plot", Tag.inserting(Component.text(area + ";" + originId)))
                );
                continue;
            }
            player.sendMessage(
                    TranslatableCaption.of("condense.moving"),
                    TagResolver.builder()
                            .tag("origin", Tag.inserting(Component.text(area + ";" + originId)))
                            .tag("possible", Tag.inserting(Component.text(area + ";" + targetId)))
                            .build()
            );
            origin.getPlotModificationManager().move(
                    Objects.requireNonNull(area.getPlotAbs(targetId)),
                    player,
                    () -> TaskManager.runTaskLater(() -> moveNext(player, area, radius, toMove), TaskTime.ticks(1L)),
                    false
            ).exceptionally(throwable -> {
                LOGGER.error("Failed to move {};{} to {}, stopping the condense task", area, originId, targetId, throwable);
                Condense.TASK = false;
                return false;
            });
            return;
        }
        Condense.TASK = false;
        player.sendMessage(TranslatableCaption.of(
                Condense.stopRequested ? "debugexec.task_cancelled" : "condense.task_complete"
        ));
    }

    /**
     * Finds the unclaimed location closest to the center that a plot, including all plots it's merged with, fits into.
     *
     * @param origin base plot to find a location for
     * @param radius radius the location has to be in
     * @return id to move the base plot to, or {@code null} if the plot doesn't fit anywhere
     * @since TODO
     */
    private @Nullable PlotId findTarget(final Plot origin, final int radius) {
        final PlotArea area = origin.getArea();
        final PlotId originId = origin.getId();
        final Set<Plot> connected = origin.getConnectedPlots();
        for (PlotId id = PlotId.of(0, 0); id.getX() <= radius && id.getY() <= radius; id = id.getNextId()) {
            final int offsetX = id.getX() - originId.getX();
            final int offsetY = id.getY() - originId.getY();
            boolean fits = true;
            for (final Plot plot : connected) {
                final PlotId target = PlotId.of(plot.getId().getX() + offsetX, plot.getId().getY() + offsetY);
                if (isOutside(target, radius) || !area.contains(target) || area.getOwnedPlotAbs(target) != null) {
                    fits = false;
                    break;
                }
            }
            if (fits) {
                return id;
            }
        }
        return null;
    }

    /**
     * Gets the base plots that are at least partially outside the radius. Large plots come first, as they are the hardest to
     * find a location for.
     *
     * @param area   area to get the plots of
     * @param radius radius to check
     * @return ids of the base plots to move
     * @since TODO
     */
    private List<PlotId> getPlotsToMove(final PlotArea area, final int radius) {
        return area.getPlots().stream()
                .filter(plot -> plot.isBasePlot() && !getPlots(plot.getConnectedPlots(), radius).isEmpty())
                .sorted(Comparator.comparingInt((Plot plot) -> plot.getConnectedPlots().size()).reversed())
                .map(Plot::getId)
                .toList();
    }

    /**
     * Gets the smallest radius that has enough space for all plots of an area.
     *
     * @param area area to get the radius for
     * @return minimum radius
     * @since TODO
     */
    private int getMinimumRadius(final PlotArea area) {
        return (int) Math.ceil(Math.sqrt(area.getPlots().size()) / 2 + 1);
    }

    /**
     * Checks if a plot id is outside the radius.
     *
     * @param id     id to check
     * @param radius radius to check
     * @return {@code true} if the id is outside the radius
     * @since TODO
     */
    private boolean isOutside(final PlotId id, final int radius) {
        return Math.abs(id.getX()) > radius || Math.abs(id.getY()) > radius;
    }

    public Set<PlotId> getPlots(Collection<Plot> plots, int radius) {
        HashSet<PlotId> outside = new HashSet<>();
        for (Plot plot : plots) {
            if (isOutside(plot.getId(), radius)) {
                outside.add(plot.getId());
            }
        }
        return outside;
    }

}
