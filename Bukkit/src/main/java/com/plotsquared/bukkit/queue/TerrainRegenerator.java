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
package com.plotsquared.bukkit.queue;

import com.sk89q.worldedit.extent.clipboard.BlockArrayClipboard;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.math.BlockVector2;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldedit.world.RegenOptions;
import com.sk89q.worldedit.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Regenerates terrain with WorldEdit in small groups of chunks.
 * <p>
 * WorldEdit creates a temporary world for each regeneration and blocks the main thread until it is done. Regenerating everything
 * at once can therefore freeze the server for a long time, while regenerating each chunk on its own repeats the expensive world
 * creation for every chunk. A group is only regenerated once its first chunk is needed, and is dropped after its last chunk.
 * </p>
 *
 * @since TODO
 */
final class TerrainRegenerator {

    private static final Logger LOGGER = LogManager.getLogger("PlotSquared/" + TerrainRegenerator.class.getSimpleName());
    /**
     * Side length of a group, in chunks
     */
    private static final int GROUP_SIZE = 4;
    /**
     * Blocks to generate around a group. Trees and ores that start in a neighboring chunk would be cut off without it
     */
    private static final int MARGIN = 16;

    private final World world;
    // The name is not available from the world anymore once it is unloaded
    private final String worldName;
    private final RegenOptions options;
    private final CuboidRegion bounds;
    private final Map<BlockVector2, Group> groups = new LinkedHashMap<>();
    private boolean failed = false;

    /**
     * @param world   world to regenerate
     * @param options options to regenerate with
     * @param bounds  blocks outside of these bounds are not regenerated
     * @param chunks  chunks to regenerate
     */
    TerrainRegenerator(
            final @NonNull World world,
            final @NonNull RegenOptions options,
            final @NonNull CuboidRegion bounds,
            final @NonNull Collection<BlockVector2> chunks
    ) {
        this.world = world;
        this.worldName = world.getName();
        this.options = options;
        this.bounds = bounds;
        final int minChunkX = bounds.getMinimumPoint().getX() >> 4;
        final int minChunkZ = bounds.getMinimumPoint().getZ() >> 4;
        final Map<BlockVector2, Group> groupsByPosition = new LinkedHashMap<>();
        for (final BlockVector2 chunk : chunks) {
            final BlockVector2 position = BlockVector2.at(
                    Math.floorDiv(chunk.getX() - minChunkX, GROUP_SIZE),
                    Math.floorDiv(chunk.getZ() - minChunkZ, GROUP_SIZE)
            );
            groupsByPosition.computeIfAbsent(position, ignored -> new Group()).chunks.add(chunk);
        }
        // Keep the chunks of a group together, so that as few groups as possible are held in memory at the same time
        for (final Group group : groupsByPosition.values()) {
            for (final BlockVector2 chunk : group.chunks) {
                this.groups.put(chunk, group);
            }
            group.remaining = group.chunks.size();
        }
    }

    /**
     * Get the chunks to regenerate, in the order they should be processed in
     */
    @NonNull Collection<BlockVector2> getChunks() {
        return Collections.unmodifiableCollection(this.groups.keySet());
    }

    /**
     * Check if the block column at the given world coordinates is regenerated
     */
    boolean contains(final int x, final int z) {
        return x >= this.bounds.getMinimumPoint().getX() && x <= this.bounds.getMaximumPoint().getX()
                && z >= this.bounds.getMinimumPoint().getZ() && z <= this.bounds.getMaximumPoint().getZ()
                && this.groups.containsKey(BlockVector2.at(x >> 4, z >> 4));
    }

    /**
     * Get the part of a chunk that is regenerated
     */
    @NonNull CuboidRegion getRegion(final @NonNull BlockVector2 chunk) {
        return getRegion(chunk, chunk);
    }

    /**
     * Get the regenerated terrain for a chunk. Must only be called once for each chunk.
     *
     * @return the terrain, or {@code null} if the chunk is not regenerated, or if the regeneration failed
     */
    @Nullable Clipboard take(final @NonNull BlockVector2 chunk) {
        final Group group = this.groups.get(chunk);
        if (group == null || this.failed) {
            return null;
        }
        if (group.terrain == null) {
            group.terrain = regenerate(group);
        }
        final Clipboard terrain = group.terrain;
        if (--group.remaining <= 0) {
            group.terrain = null;
        }
        return terrain;
    }

    private @Nullable Clipboard regenerate(final @NonNull Group group) {
        BlockVector2 min = group.chunks.get(0);
        BlockVector2 max = min;
        for (final BlockVector2 chunk : group.chunks) {
            min = min.getMinimum(chunk);
            max = max.getMaximum(chunk);
        }
        final CuboidRegion region = getRegion(min, max);
        // The clipboard ignores the blocks in the margin
        final Clipboard terrain = new BlockArrayClipboard(region);
        final CuboidRegion regionWithMargin = new CuboidRegion(
                this.world,
                region.getMinimumPoint().subtract(MARGIN, 0, MARGIN),
                region.getMaximumPoint().add(MARGIN, 0, MARGIN)
        );
        try {
            if (this.world.regenerate(regionWithMargin, terrain, this.options)) {
                return terrain;
            }
            LOGGER.error("WorldEdit could not regenerate the terrain in world {}", this.worldName);
        } catch (final Throwable throwable) {
            LOGGER.error("Failed to regenerate the terrain in world {}", this.worldName, throwable);
        }
        // Do not block the main thread again for each of the remaining groups
        this.failed = true;
        return null;
    }

    private @NonNull CuboidRegion getRegion(final @NonNull BlockVector2 minChunk, final @NonNull BlockVector2 maxChunk) {
        final BlockVector3 min = this.bounds.getMinimumPoint();
        final BlockVector3 max = this.bounds.getMaximumPoint();
        return new CuboidRegion(
                this.world,
                BlockVector3.at(
                        Math.max(min.getX(), minChunk.getX() << 4),
                        min.getY(),
                        Math.max(min.getZ(), minChunk.getZ() << 4)
                ),
                BlockVector3.at(
                        Math.min(max.getX(), (maxChunk.getX() << 4) + 15),
                        max.getY(),
                        Math.min(max.getZ(), (maxChunk.getZ() << 4) + 15)
                )
        );
    }

    private static final class Group {

        private final List<BlockVector2> chunks = new ArrayList<>();
        private int remaining;
        private @Nullable Clipboard terrain;

    }

}
