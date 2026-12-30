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

import com.google.common.base.Charsets;
import com.google.inject.Inject;
import com.plotsquared.core.PlotSquared;
import com.plotsquared.core.configuration.caption.StaticCaption;
import com.plotsquared.core.configuration.caption.TranslatableCaption;
import com.plotsquared.core.player.PlotPlayer;
import com.plotsquared.core.plot.PlotArea;
import com.plotsquared.core.plot.PlotId;
import com.plotsquared.core.plot.world.PlotAreaManager;
import com.plotsquared.core.plot.world.SinglePlotArea;
import com.plotsquared.core.plot.world.SinglePlotAreaManager;
import com.plotsquared.core.util.WorldUtil;
import com.plotsquared.core.util.task.RunnableVal2;
import com.plotsquared.core.util.task.RunnableVal3;
import com.plotsquared.core.util.task.TaskManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.checkerframework.checker.nullness.qual.NonNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

@CommandDeclaration(command = "debugimportworlds",
        permission = "plots.admin",
        requiredType = RequiredType.CONSOLE,
        category = CommandCategory.TELEPORT)
public class DebugImportWorlds extends Command {

    private static final Logger LOGGER = LogManager.getLogger("PlotSquared/" + DebugImportWorlds.class.getSimpleName());

    // They must not be imported, even if they are disabled and therefore not loaded
    private static final Set<String> VANILLA_DIMENSIONS = Set.of("overworld", "the_nether", "the_end");

    private final PlotAreaManager plotAreaManager;
    private final WorldUtil worldUtil;

    @Inject
    public DebugImportWorlds(
            final @NonNull PlotAreaManager plotAreaManager,
            final @NonNull WorldUtil worldUtil
    ) {
        super(MainCommand.getInstance(), true);
        this.plotAreaManager = plotAreaManager;
        this.worldUtil = worldUtil;
    }

    @Override
    public CompletableFuture<Boolean> execute(
            PlotPlayer<?> player, String[] args,
            RunnableVal3<Command, Runnable, Runnable> confirm,
            RunnableVal2<Command, CommandResult> whenDone
    ) throws CommandException {
        // UUID.nameUUIDFromBytes(("OfflinePlayer:" + player.getName()).getBytes(Charsets.UTF_8))
        if (!(this.plotAreaManager instanceof SinglePlotAreaManager)) {
            player.sendMessage(TranslatableCaption.of("debugimportworlds.single_plot_area"));
            return CompletableFuture.completedFuture(false);
        }
        SinglePlotArea area = ((SinglePlotAreaManager) this.plotAreaManager).getArea();
        Path container = PlotSquared.platform().worldContainer().toPath();
        if (WorldUtil.isModernServerLevelStructure()) {
            container = container.resolve("dimensions").resolve("minecraft");
        }
        if (container.equals(Path.of("."))) {
            player.sendMessage(TranslatableCaption.of("debugimportworlds.world_container"));
            return CompletableFuture.completedFuture(false);
        }
        final Path finalContainer = container;
        // The folder of a loaded world can be named differently, such as "overworld" for "world"
        final Set<Path> worldFolders = new HashSet<>();
        for (final String world : this.plotAreaManager.getAllWorlds()) {
            if (this.worldUtil.isWorld(world)) {
                worldFolders.add(PlotSquared.platform().getPlatformWorld(world).getWorldFolder().toAbsolutePath().normalize());
            }
        }
        // Fetching the players may block, which is not allowed on the main thread
        TaskManager.runTaskAsync(() -> {
            try (Stream<Path> stream = Files.walk(finalContainer, 1)) {
                stream.filter(Predicate.not(p -> p.equals(finalContainer))) // skip container / root
                        .map(path -> new PathWithName(path, path.getFileName().toString()))
                        .filter(p -> !this.worldUtil.isWorld(p.name()))
                        .filter(p -> !worldFolders.contains(p.path().toAbsolutePath().normalize()))
                        .filter(p -> !VANILLA_DIMENSIONS.contains(p.name()))
                        .filter(p -> PlotId.fromStringOrNull(p.name()) == null)
                        .toList()
                        .forEach(new ImportAction(player, area, finalContainer));
            } catch (Exception e) {
                LOGGER.error("Failed to import world", e);
                player.sendMessage(StaticCaption.of("<red>World import failed. Check console.</red>"));
                return;
            }
            player.sendMessage(TranslatableCaption.of("debugimportworlds.done"));
        });
        return CompletableFuture.completedFuture(true);
    }

    /**
     * A directory path paired with its file name, used while filtering candidate world folders for import.
     */
    private record PathWithName(Path path, String name) {

    }

    private static class ImportAction implements Consumer<PathWithName> {

        private final PlotPlayer<?> player;
        private final PlotArea area;
        private final Path container;

        private PlotId id = PlotId.of(0, 0);

        private ImportAction(final PlotPlayer<?> player, final PlotArea area, final Path container) {
            this.player = player;
            this.area = area;
            this.container = container;
        }

        @Override
        public void accept(final PathWithName p) {
            UUID uuid;
            if (p.name().length() > 16) {
                try {
                    uuid = UUID.fromString(p.name());
                } catch (IllegalArgumentException ignored) {
                    LOGGER.warn("Skipping {}, as it is neither a player name nor a UUID", p.name());
                    return;
                }
            } else {
                this.player.sendMessage(TranslatableCaption.of("players.fetching_player"));
                uuid = PlotSquared.get().getImpromptuUUIDPipeline().getSingle(p.name(), 60000L);
            }
            if (uuid == null) {
                uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + p.name()).getBytes(Charsets.UTF_8));
            }
            Path target;
            while (Files.exists(target = this.container.resolve(this.id.toUnderscoreSeparatedString()))
                    || this.area.getOwnedPlotAbs(this.id) != null) {
                this.id = this.id.getNextId();
            }
            try {
                Files.move(p.path(), target);
                Objects.requireNonNull(this.area.getPlot(this.id)).setOwner(uuid);
            } catch (IOException e) {
                LOGGER.error("Failed to import world: Failed to move world", e);
            }
        }

    }

}
