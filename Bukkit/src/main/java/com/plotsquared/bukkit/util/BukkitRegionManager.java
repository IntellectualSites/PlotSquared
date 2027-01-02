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
package com.plotsquared.bukkit.util;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.plotsquared.core.inject.factory.ProgressSubscriberFactory;
import com.plotsquared.core.location.Location;
import com.plotsquared.core.player.PlotPlayer;
import com.plotsquared.core.plot.Plot;
import com.plotsquared.core.plot.PlotArea;
import com.plotsquared.core.plot.PlotManager;
import com.plotsquared.core.queue.GlobalBlockQueue;
import com.plotsquared.core.queue.QueueCoordinator;
import com.plotsquared.core.util.RegionManager;
import com.plotsquared.core.util.WorldUtil;
import com.plotsquared.core.util.entity.EntityCategories;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.bukkit.BukkitWorld;
import com.sk89q.worldedit.regions.CuboidRegion;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

import static com.plotsquared.core.util.entity.EntityCategories.CAP_ANIMAL;
import static com.plotsquared.core.util.entity.EntityCategories.CAP_ENTITY;
import static com.plotsquared.core.util.entity.EntityCategories.CAP_MISC;
import static com.plotsquared.core.util.entity.EntityCategories.CAP_MOB;
import static com.plotsquared.core.util.entity.EntityCategories.CAP_MONSTER;
import static com.plotsquared.core.util.entity.EntityCategories.CAP_VEHICLE;

@Singleton
public class BukkitRegionManager extends RegionManager {

    private static final Logger LOGGER = LogManager.getLogger("PlotSquared/" + BukkitRegionManager.class.getSimpleName());

    private final GlobalBlockQueue blockQueue;
    /**
     * Regenerations that wait for the current one to finish. The current one is the first element.
     */
    private final Queue<QueueCoordinator> regenerations = new ArrayDeque<>();

    @Inject
    public BukkitRegionManager(
            @NonNull WorldUtil worldUtil, @NonNull GlobalBlockQueue blockQueue, @NonNull
    ProgressSubscriberFactory subscriberFactory
    ) {
        super(worldUtil, blockQueue, subscriberFactory);
        this.blockQueue = blockQueue;
    }

    @Override
    public boolean handleClear(
            @NonNull Plot plot,
            @Nullable Runnable whenDone,
            @NonNull PlotManager manager,
            @Nullable PlotPlayer<?> player
    ) {
        return false;
    }

    @Override
    public int[] countEntities(@NonNull Plot plot) {
        final Plot basePlot = plot.getBasePlot(false);
        final int[] existing = (int[]) basePlot.getMeta("EntityCount");
        if (existing != null && (System.currentTimeMillis() - (long) basePlot.getMeta("EntityCountTime") < 1000)) {
            return existing.clone();
        }
        final PlotArea area = basePlot.getArea();
        final World world = BukkitUtil.getWorld(area.getWorldName());
        // Regions of merged plots can share chunks, so collect them first to not count entities twice
        final Set<Chunk> chunks = new HashSet<>();
        for (final CuboidRegion region : basePlot.getRegions()) {
            for (int x = region.getMinimumPoint().getX() >> 4; x <= region.getMaximumPoint().getX() >> 4; x++) {
                for (int z = region.getMinimumPoint().getZ() >> 4; z <= region.getMaximumPoint().getZ() >> 4; z++) {
                    if (world.isChunkLoaded(x, z)) {
                        chunks.add(world.getChunkAt(x, z));
                    }
                }
            }
        }
        final int[] count = new int[6];
        for (final Chunk chunk : chunks) {
            for (final Entity entity : chunk.getEntities()) {
                if (basePlot.equals(area.getPlot(BukkitUtil.adapt(entity.getLocation())))) {
                    count(count, entity);
                }
            }
        }
        basePlot.setMeta("EntityCount", count);
        basePlot.setMeta("EntityCountTime", System.currentTimeMillis());
        return count.clone();
    }

    @Override
    public boolean regenerateRegion(
            final @NonNull Location pos1,
            final @NonNull Location pos2,
            final boolean ignoreAugment,
            final @Nullable Runnable whenDone
    ) {
        final BukkitWorld world = (BukkitWorld) worldUtil.getWeWorld(pos1.getWorldName());

        // Only blocks inside the region are written, so roads and neighboring plots in the same chunks are not touched
        final QueueCoordinator queue = blockQueue.getNewQueue(world);
        queue.setRegenRegion(new CuboidRegion(
                pos1.getBlockVector3().withY(world.getMinY()),
                pos2.getBlockVector3().withY(world.getMaxY())
        ));
        queue.setCompleteTask(() -> {
            try {
                if (whenDone != null) {
                    whenDone.run();
                }
            } finally {
                startNextRegeneration();
            }
        });
        // Each regeneration blocks the main thread several times. Running them one after another prevents these from adding up
        // in a single tick if several plots are cleared at the same time
        final boolean start;
        synchronized (this.regenerations) {
            start = this.regenerations.isEmpty();
            this.regenerations.add(queue);
        }
        if (start) {
            try {
                queue.enqueue();
            } catch (final RuntimeException e) {
                startNextRegeneration();
                throw e;
            }
        }
        return true;
    }

    private void startNextRegeneration() {
        while (true) {
            final QueueCoordinator next;
            synchronized (this.regenerations) {
                this.regenerations.poll();
                next = this.regenerations.peek();
            }
            if (next == null) {
                return;
            }
            try {
                next.enqueue();
                return;
            } catch (final RuntimeException e) {
                // For example if the world was unloaded in the meantime. This must not block the remaining regenerations
                LOGGER.error("Failed to start regenerating the terrain", e);
            }
        }
    }

    @Override
    public void clearAllEntities(@NonNull Location pos1, @NonNull Location pos2) {
        String world = pos1.getWorldName();

        final World bukkitWorld = BukkitUtil.getWorld(world);
        final List<Entity> entities;
        if (bukkitWorld != null) {
            entities = new ArrayList<>(bukkitWorld.getEntities());
        } else {
            entities = new ArrayList<>();
        }

        int bx = pos1.getX();
        int bz = pos1.getZ();
        // The maximum corner is a block position: the block itself extends up to (but excluding) max + 1
        int tx = pos2.getX() + 1;
        int tz = pos2.getZ() + 1;
        for (Entity entity : entities) {
            if (!(entity instanceof Player)) {
                // Use the bounding box, so entities on the edge blocks or partially inside the wall are removed too
                BoundingBox box = entity.getBoundingBox();
                boolean overlaps = box.getMaxX() > bx && box.getMinX() < tx && box.getMaxZ() > bz && box.getMinZ() < tz;
                // Entities without a width (e.g. marker armor stands) don't overlap when they are exactly on the minimum edge
                org.bukkit.Location location = entity.getLocation();
                boolean inside = location.getX() >= bx && location.getX() < tx && location.getZ() >= bz && location.getZ() < tz;
                // Keep entities that stand in a neighboring plot and only overhang the border (narrow or no road)
                if (inside || overlaps && BukkitUtil.adapt(location).getOwnedPlot() == null) {
                    if (entity.hasMetadata("ps-tmp-teleport")) {
                        continue;
                    }
                    entity.remove();
                }
            }
        }
    }

    private void count(int[] count, @NonNull Entity entity) {
        final com.sk89q.worldedit.world.entity.EntityType entityType = BukkitAdapter.adapt(entity.getType());

        if (EntityCategories.PLAYER.contains(entityType)) {
            return;
        } else if (EntityCategories.PROJECTILE.contains(entityType) || EntityCategories.OTHER.contains(entityType) || EntityCategories.HANGING
                .contains(entityType)) {
            count[CAP_MISC]++;
        } else if (EntityCategories.ANIMAL.contains(entityType) || EntityCategories.VILLAGER.contains(entityType) || EntityCategories.TAMEABLE
                .contains(entityType)) {
            count[CAP_MOB]++;
            count[CAP_ANIMAL]++;
        } else if (EntityCategories.VEHICLE.contains(entityType)) {
            count[CAP_VEHICLE]++;
        } else if (EntityCategories.HOSTILE.contains(entityType)) {
            count[CAP_MOB]++;
            count[CAP_MONSTER]++;
        }
        count[CAP_ENTITY]++;
    }

}
