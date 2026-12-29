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
import com.plotsquared.core.location.Location;
import com.plotsquared.core.plot.Plot;
import com.plotsquared.core.plot.PlotArea;
import com.plotsquared.core.plot.PlotId;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Painting;
import org.bukkit.entity.Villager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class EntityMoveTest5073 extends JavaPlugin {

    private final Map<Integer, List<String>> before = new HashMap<>();
    private PlotArea area;
    private World world;
    private int checked;
    private int failed;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        area = PlotSquared.get().getPlotAreaManager().getPlotAreaByString(args[0]);
        world = Bukkit.getWorld(area.getWorldName());
        checked = 0;
        failed = 0;
        for (int x = 10; x <= 16; x += 2) {
            plot(x).getPlotModificationManager().create(new UUID(0, x), false);
            build(x);
            before.put(x, entities(x));
        }
        getLogger().info("Build done, " + before.get(10).size() + " entities per plot");
        Bukkit.getScheduler().runTaskLater(this, this::move, 20);
        return true;
    }

    private void move() {
        CompletableFuture<Void> moved = new CompletableFuture<>();
        CompletableFuture<Void> swapped = new CompletableFuture<>();
        CompletableFuture<Boolean> copied = plot(16).getPlotModificationManager().copy(plot(18), null);
        plot(10).getPlotModificationManager().move(plot(1), null, () -> moved.complete(null), false);
        plot(12).getPlotModificationManager().move(plot(14), null, () -> swapped.complete(null), true);
        // Entities may be added shortly after the blocks
        CompletableFuture.allOf(moved, swapped, copied)
                .thenRun(() -> Bukkit.getScheduler().runTaskLater(this, this::checkAll, 100));
    }

    private void checkAll() {
        check("Moved plot", before.get(10), 1);
        check("Old location", List.of(), 10);
        check("First swapped plot", before.get(12), 14);
        check("Second swapped plot", before.get(14), 12);
        check("Copied plot", before.get(16), 16);
        check("Copy", before.get(16), 18);
        getLogger().info("Result: " + checked + " checked, " + failed + " failed");
    }

    private Plot plot(int x) {
        return area.getPlotAbs(PlotId.of(x, 0));
    }

    private void build(int plotX) {
        String name = "Plot " + plotX;
        world.spawn(at(plotX, 5.5, 63, 5.5), ArmorStand.class).setCustomName(name);
        // Entities at the exact same location
        for (int i = 0; i < 3; i++) {
            world.spawn(at(plotX, 10.5, 63, 5.5), ArmorStand.class).setCustomName(name + " stacked " + i);
        }
        for (int x = 5; x < 15; x++) {
            for (int y = 63; y < 68; y++) {
                at(plotX, x, y, 15).getBlock().setType(Material.STONE);
            }
        }
        world.spawn(at(plotX, 6, 64, 16), ItemFrame.class, frame -> frame.setFacingDirection(BlockFace.SOUTH, true));
        world.spawn(at(plotX, 10, 65, 16), Painting.class, painting -> painting.setFacingDirection(BlockFace.SOUTH, true));
        Villager villager = world.spawn(at(plotX, 20.5, 63, 20.5), Villager.class);
        villager.setCustomName(name + " rider");
        villager.setAI(false);
        world.spawn(at(plotX, 20.5, 63, 20.5), Minecart.class).addPassenger(villager);
    }

    private org.bukkit.Location at(int plotX, double x, double y, double z) {
        Location bottom = plot(plotX).getBottomAbs();
        return new org.bukkit.Location(world, bottom.getX() + x, y, bottom.getZ() + z);
    }

    private void check(String name, List<String> expected, int plotX) {
        List<String> actual = entities(plotX);
        checked++;
        if (actual.equals(expected)) {
            getLogger().info(name + ": correct");
        } else {
            failed++;
            getLogger().warning(name + ": expected " + expected + " but got " + actual);
        }
    }

    // Entities of a plot with their position relative to it
    private List<String> entities(int plotX) {
        Location bottom = plot(plotX).getBottomAbs();
        Location top = plot(plotX).getTopAbs();
        List<String> entities = new ArrayList<>();
        for (int chunkX = bottom.getX() >> 4; chunkX <= top.getX() >> 4; chunkX++) {
            for (int chunkZ = bottom.getZ() >> 4; chunkZ <= top.getZ() >> 4; chunkZ++) {
                for (Entity entity : world.getChunkAt(chunkX, chunkZ).getEntities()) {
                    // Natural mobs have no name
                    if (entity.getCustomName() == null && !(entity instanceof Minecart)
                            && !(entity instanceof ItemFrame) && !(entity instanceof Painting)) {
                        continue;
                    }
                    entities.add(String.format(
                            "%s %s %.1f %.1f %.1f%s", entity.getType(), entity.getCustomName(),
                            entity.getLocation().getX() - bottom.getX(), entity.getLocation().getY(),
                            entity.getLocation().getZ() - bottom.getZ(), entity.isInsideVehicle() ? " riding" : ""
                    ));
                }
            }
        }
        entities.sort(null);
        return entities;
    }

}
