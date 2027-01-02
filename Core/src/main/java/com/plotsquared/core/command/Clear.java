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
import com.plotsquared.core.backup.BackupManager;
import com.plotsquared.core.configuration.Settings;
import com.plotsquared.core.configuration.caption.TranslatableCaption;
import com.plotsquared.core.events.PlotFlagRemoveEvent;
import com.plotsquared.core.events.Result;
import com.plotsquared.core.events.TeleportCause;
import com.plotsquared.core.permissions.Permission;
import com.plotsquared.core.player.PlotPlayer;
import com.plotsquared.core.plot.Plot;
import com.plotsquared.core.plot.flag.PlotFlag;
import com.plotsquared.core.plot.flag.implementations.AnalysisFlag;
import com.plotsquared.core.plot.flag.implementations.DoneFlag;
import com.plotsquared.core.queue.GlobalBlockQueue;
import com.plotsquared.core.util.EconHandler;
import com.plotsquared.core.util.EventDispatcher;
import com.plotsquared.core.util.TabCompletions;
import com.plotsquared.core.util.task.RunnableVal2;
import com.plotsquared.core.util.task.RunnableVal3;
import com.plotsquared.core.util.task.TaskManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;

@CommandDeclaration(command = "clear",
        requiredType = RequiredType.NONE,
        permission = "plots.clear",
        category = CommandCategory.APPEARANCE,
        usage = "/plot clear [-b to skip the backup]",
        aliases = "reset",
        confirmation = true)
public class Clear extends Command {

    private final EventDispatcher eventDispatcher;
    @SuppressWarnings({"unused", "FieldCanBeLocal"})
    private final GlobalBlockQueue blockQueue;
    private final EconHandler econHandler;

    @Inject
    public Clear(
            final @NonNull EventDispatcher eventDispatcher,
            final @NonNull GlobalBlockQueue blockQueue,
            final @NonNull EconHandler econHandler
    ) {
        super(MainCommand.getInstance(), true);
        this.eventDispatcher = eventDispatcher;
        this.blockQueue = blockQueue;
        this.econHandler = econHandler;
    }

    @Override
    public CompletableFuture<Boolean> execute(
            final PlotPlayer<?> player, String[] args,
            RunnableVal3<Command, Runnable, Runnable> confirm,
            RunnableVal2<Command, CommandResult> whenDone
    ) throws CommandException {
        final boolean skipBackup = args.length == 1 && args[0].equalsIgnoreCase(BackupManager.SKIP_BACKUP_FLAG);
        if (args.length != 0 && !skipBackup) {
            sendUsage(player);
            return CompletableFuture.completedFuture(false);
        }
        if (skipBackup && !player.hasPermission(Permission.PERMISSION_BACKUP_BYPASS, true)) {
            return CompletableFuture.completedFuture(false);
        }
        final Plot plot = check(player.getCurrentPlot(), TranslatableCaption.of("errors.not_in_plot"));
        Result eventResult = this.eventDispatcher.callClear(plot).getEventResult();
        if (eventResult == Result.DENY) {
            player.sendMessage(
                    TranslatableCaption.of("events.event_denied"),
                    TagResolver.resolver("value", Tag.inserting(Component.text("Clear")))
            );
            return CompletableFuture.completedFuture(true);
        }
        if (plot.getVolume() > Integer.MAX_VALUE) {
            player.sendMessage(TranslatableCaption.of("schematics.schematic_too_large"));
            return CompletableFuture.completedFuture(true);
        }
        boolean force = eventResult == Result.FORCE;
        checkTrue(
                force || plot.isOwner(player.getUUID()) || player.hasPermission("plots.admin.command.clear"),
                TranslatableCaption.of("permission.no_plot_perms")
        );
        checkTrue(plot.getRunning() == 0, TranslatableCaption.of("errors.wait_for_timer"));
        checkTrue(
                force || !Settings.Done.RESTRICT_BUILDING || !DoneFlag.isDone(plot) || player.hasPermission("plots.continue"),
                TranslatableCaption.of("done.done_already_done")
        );
        if (!CommandPrice.checkAffordable(
                this.econHandler,
                player,
                CommandPrice.get(this.econHandler, player, plot, "clear")
        )) {
            return CompletableFuture.completedFuture(false);
        }
        confirm.run(this, () -> {
            // The balance or the price may have changed until the command was confirmed
            final double price = CommandPrice.get(this.econHandler, player, plot, "clear");
            if (!CommandPrice.checkAffordable(this.econHandler, player, price)) {
                return;
            }
            if (Settings.Teleport.ON_CLEAR) {
                plot.getPlayersInPlot().forEach(playerInPlot -> plot.teleportPlayer(playerInPlot, TeleportCause.COMMAND_CLEAR,
                        result -> {
                        }
                ));
            }
            BackupManager.backup(player, plot, skipBackup, () -> {
                final long start = System.currentTimeMillis();
                boolean result = plot.getPlotModificationManager().clear(true, false, player, () -> TaskManager.runTask(() -> {
                    plot.removeRunning();
                    // If the state changes, then mark it as no longer done
                    if (DoneFlag.isDone(plot)) {
                        PlotFlag<?, ?> plotFlag =
                                plot.getFlagContainer().getFlag(DoneFlag.class);
                        PlotFlagRemoveEvent event = this.eventDispatcher
                                .callFlagRemove(plotFlag, plot);
                        if (event.getEventResult() != Result.DENY) {
                            plot.removeFlag(event.getFlag());
                        }
                    }
                    if (!plot.getFlag(AnalysisFlag.class).isEmpty()) {
                        PlotFlag<?, ?> plotFlag =
                                plot.getFlagContainer().getFlag(AnalysisFlag.class);
                        PlotFlagRemoveEvent event = this.eventDispatcher
                                .callFlagRemove(plotFlag, plot);
                        if (event.getEventResult() != Result.DENY) {
                            plot.removeFlag(event.getFlag());
                        }
                    }
                    player.sendMessage(
                            TranslatableCaption.of("working.clearing_done"),
                            TagResolver.builder()
                                    .tag("world", Tag.inserting(Component.text(plot.getArea().getWorldName())))
                                    .tag("amount", Tag.inserting(Component.text(System.currentTimeMillis() - start)))
                                    .tag("plot", Tag.inserting(Component.text(plot.getId().toString())))
                                    .build()
                    );
                    this.eventDispatcher.callPostPlotClear(player, plot);
                }), () -> {
                    plot.removeRunning();
                    player.sendMessage(TranslatableCaption.of("errors.error_console"));
                    CommandPrice.refund(this.econHandler, player, price);
                });
                if (!result) {
                    player.sendMessage(TranslatableCaption.of("errors.wait_for_timer"));
                } else {
                    plot.addRunning();
                    CommandPrice.withdraw(this.econHandler, player, price);
                }
            });
        }, null);
        return CompletableFuture.completedFuture(true);
    }

    @Override
    public String getUsage(final PlotPlayer<?> player) {
        return player.hasPermission(Permission.PERMISSION_BACKUP_BYPASS) ? getUsage() : getCommandString();
    }

    @Override
    public Collection<Command> tab(final PlotPlayer<?> player, final String[] args, final boolean space) {
        if (args.length != 1) {
            return Collections.emptyList();
        }
        return TabCompletions.completeSkipBackupFlag(player, args[0]);
    }

}
