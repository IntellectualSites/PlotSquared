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
import com.plotsquared.core.PlotSquared;
import com.plotsquared.core.command.Condense;
import com.plotsquared.core.location.Location;
import com.plotsquared.core.plot.Plot;
import com.plotsquared.core.plot.PlotArea;
import com.plotsquared.core.plot.PlotId;
import com.plotsquared.core.queue.QueueCoordinator;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class CondenseTest5071 extends JavaPlugin {

    // Single, 1x2, 2x2 and L-shaped plots
    private static final int[][][] SHAPES = {
            {{0, 0}}, {{0, 0}, {1, 0}}, {{0, 0}, {0, 1}}, {{0, 0}, {1, 0}, {0, 1}, {1, 1}}, {{0, 0}, {1, 0}, {0, 1}}
    };
    private static final Material[] MATERIALS = {Material.GOLD_BLOCK, Material.DIAMOND_BLOCK, Material.EMERALD_BLOCK};
    private static final int AMOUNT = 12;
    private static final int RANGE = 12;
    private static final int RADIUS = 4;
    // Has to be an unclaimed part of the world
    private static final int UNTOUCHED = 60;

    private final Map<UUID, List<PlotId>> origins = new LinkedHashMap<>();
    private final Map<UUID, List<String>> snapshots = new LinkedHashMap<>();
    private PlotArea area;
    private World world;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        area = PlotSquared.get().getPlotAreaManager().getPlotAreaByString(args[0]);
        world = Bukkit.getWorld(area.getWorldName());
        claim(new Random(args.length > 1 ? Long.parseLong(args[1]) : 1));
        return true;
    }

    private void claim(Random random) {
        Set<PlotId> used = new HashSet<>();
        Deque<List<PlotId>> merges = new ArrayDeque<>();
        while (origins.size() < AMOUNT) {
            int x = random.nextInt(2 * RANGE) - RANGE;
            int y = random.nextInt(2 * RANGE) - RANGE;
            List<PlotId> ids = new ArrayList<>();
            for (int[] offset : SHAPES[random.nextInt(SHAPES.length)]) {
                ids.add(PlotId.of(x + offset[0], y + offset[1]));
            }
            if (ids.stream().anyMatch(used::contains)) {
                continue;
            }
            used.addAll(ids);
            UUID owner = new UUID(0, origins.size() + 1);
            PlotSquared.get().getImpromptuUUIDPipeline().storeImmediately("Owner" + origins.size(), owner);
            ids.forEach(id -> area.getPlotAbs(id).getPlotModificationManager().create(owner, false));
            if (ids.size() == 4) {
                merges.add(ids);
            } else {
                ids.stream().skip(1).forEach(id -> merges.add(List.of(ids.get(0), id)));
            }
            origins.put(owner, ids);
        }
        mergeNext(merges);
    }

    // Merges one after another, so that all roads are removed before building
    private void mergeNext(Deque<List<PlotId>> merges) {
        if (merges.isEmpty()) {
            getLogger().info("Claimed " + area.getPlots().size() + " plots");
            build();
        } else {
            area.mergePlots(merges.poll(), true, () -> Bukkit.getScheduler().runTask(this, () -> mergeNext(merges)));
        }
    }

    private void build() {
        // Plots claimed through the API don't have the walls of claimed plots yet
        QueueCoordinator queue = area.getQueue();
        area.getPlots().forEach(plot -> area.getPlotManager().claimPlot(plot, queue));
        queue.setCompleteTask(() -> {
            int count = 0;
            for (Map.Entry<UUID, List<PlotId>> entry : origins.entrySet()) {
                for (PlotId id : entry.getValue()) {
                    Location bottom = area.getPlotManager().getPlotBottomLocAbs(id);
                    int x = bottom.getX();
                    int z = bottom.getZ();
                    Material material = MATERIALS[count++ % MATERIALS.length];
                    for (int y = 59; y < 70; y++) {
                        world.getBlockAt(x + 3, y, z + 4).setType(material);
                    }
                    Block chest = world.getBlockAt(x + 8, 66, z + 8);
                    chest.setType(Material.CHEST);
                    ((Chest) chest.getState()).getInventory().addItem(new ItemStack(material, 1 + count % 60));
                    world.spawn(new org.bukkit.Location(world, x + 12.5, 63, z + 12.5), ArmorStand.class);
                    world.getBlockAt(x + 15, 64, z + 15).setType(Material.STONE);
                    world.spawn(
                            new org.bukkit.Location(world, x + 15, 64, z + 16), ItemFrame.class,
                            frame -> frame.setFacingDirection(BlockFace.SOUTH, true)
                    );
                }
                snapshots.put(entry.getKey(), scan(entry.getValue(), 0, 0));
            }
            getLogger().info("Build done");
            Bukkit.getScheduler().runTask(this, this::condense);
        });
        queue.enqueue();
    }

    private void condense() {
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "plot condense " + area.getWorldName() + " start " + RADIUS);
        Bukkit.getScheduler().runTaskTimer(this, task -> {
            if (!Condense.TASK) {
                task.cancel();
                // The walls of the last plot are placed after the task is done
                Bukkit.getScheduler().runTaskLater(this, this::check, 100);
            }
        }, 20, 20);
    }

    private void check() {
        int moved = 0;
        int failed = 0;
        for (Map.Entry<UUID, List<PlotId>> entry : origins.entrySet()) {
            List<PlotId> ids = entry.getValue();
            List<Plot> plots = area.getPlots().stream().filter(plot -> entry.getKey().equals(plot.getOwnerAbs())).toList();
            List<String> errors = new ArrayList<>();
            if (plots.size() != ids.size() || plots.get(0).getConnectedPlots().size() != ids.size()) {
                errors.add("plots or merges are missing");
            } else {
                // The first id of every shape is the one with the lowest x and y
                int offsetX = plots.stream().mapToInt(plot -> plot.getId().getX()).min().orElseThrow() - ids.get(0).getX();
                int offsetY = plots.stream().mapToInt(plot -> plot.getId().getY()).min().orElseThrow() - ids.get(0).getY();
                boolean wasOutside = ids.stream().anyMatch(id -> isOutside(id));
                boolean hasMoved = offsetX != 0 || offsetY != 0;
                if (hasMoved) {
                    moved++;
                }
                if (hasMoved && !wasOutside) {
                    errors.add("moved although it was inside the radius");
                }
                if (plots.stream().anyMatch(plot -> isOutside(plot.getId()))) {
                    errors.add("still outside the radius");
                }
                compare("content", snapshots.get(entry.getKey()), scan(ids, offsetX, offsetY), errors);
                if (countEntities(ids, offsetX, offsetY) != 2 * ids.size()) {
                    errors.add("wrong amount of entities");
                }
                if (hasMoved && ids.stream().allMatch(id -> area.getOwnedPlotAbs(id) == null)) {
                    List<String> untouched = scan(ids, UNTOUCHED - ids.get(0).getX(), UNTOUCHED - ids.get(0).getY());
                    compare("old location", untouched, scan(ids, 0, 0), errors);
                    if (countEntities(ids, 0, 0) != 0) {
                        errors.add("entities left at the old location");
                    }
                }
            }
            if (!errors.isEmpty()) {
                failed++;
                getLogger().warning(ids + ": " + String.join(", ", errors));
            }
        }
        getLogger().info("Moved " + moved + " bases");
        getLogger().info("Result: " + origins.size() + " checked, " + failed + " failed");
    }

    private boolean isOutside(PlotId id) {
        return Math.abs(id.getX()) > RADIUS || Math.abs(id.getY()) > RADIUS;
    }

    private void compare(String name, List<String> expected, List<String> actual, List<String> errors) {
        int different = 0;
        for (int i = 0; i < expected.size(); i++) {
            if (!expected.get(i).equals(actual.get(i))) {
                different++;
            }
        }
        if (different > 0) {
            errors.add(name + " has " + different + " different blocks");
        }
    }

    // Blocks of the plots, their walls and the roads between merged plots
    private List<String> scan(List<PlotId> ids, int offsetX, int offsetY) {
        List<String> blocks = new ArrayList<>();
        for (PlotId id : ids) {
            PlotId target = PlotId.of(id.getX() + offsetX, id.getY() + offsetY);
            Location bottom = area.getPlotManager().getPlotBottomLocAbs(target);
            Location top = area.getPlotManager().getPlotTopLocAbs(target);
            int endX = top.getX() + (ids.contains(PlotId.of(id.getX() + 1, id.getY())) ? 7 : 3);
            int endZ = top.getZ() + (ids.contains(PlotId.of(id.getX(), id.getY() + 1)) ? 7 : 3);
            for (int x = bottom.getX() - 3; x <= endX; x++) {
                for (int z = bottom.getZ() - 3; z <= endZ; z++) {
                    if (x == top.getX() + 7 && z == top.getZ() + 7) {
                        continue; // Wall of the plot to the south east, which may not be part of the shape
                    }
                    for (int y = 58; y < 71; y++) {
                        Block block = world.getBlockAt(x, y, z);
                        String name = block.getType().name();
                        if (name.endsWith("_SIGN")) {
                            name = "AIR"; // The sign contains the plot id
                        } else if (block.getState(false) instanceof Chest chest) {
                            name += List.of(String.valueOf(chest.getInventory().getItem(0)));
                        }
                        blocks.add(name);
                    }
                }
            }
        }
        return blocks;
    }

    private int countEntities(List<PlotId> ids, int offsetX, int offsetY) {
        int count = 0;
        for (PlotId id : ids) {
            Location bottom = area.getPlotManager().getPlotBottomLocAbs(PlotId.of(id.getX() + offsetX, id.getY() + offsetY));
            org.bukkit.Location center = new org.bukkit.Location(world, bottom.getX() + 14, 64, bottom.getZ() + 14);
            center.getChunk().getEntities();
            for (Entity entity : world.getNearbyEntities(center, 6, 6, 6)) {
                if (entity instanceof ArmorStand || entity instanceof ItemFrame) {
                    count++;
                }
            }
        }
        return count;
    }

}
