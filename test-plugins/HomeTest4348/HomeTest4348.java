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
import com.plotsquared.core.location.BlockLoc;
import com.plotsquared.core.location.Location;
import com.plotsquared.core.plot.Plot;
import com.plotsquared.core.plot.PlotArea;
import com.plotsquared.core.plot.PlotId;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class HomeTest4348 extends JavaPlugin {

    private final List<CompletableFuture<Boolean>> results = new ArrayList<>();
    private PlotArea area;
    private World world;
    private int nextPlot;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        area = PlotSquared.get().getPlotAreaManager().getPlotAreaByString(args[0]);
        world = Bukkit.getWorld(area.getWorldName());
        results.clear();
        nextPlot = 10;

        Location top = area.getPlotAbs(PlotId.of(10, 10)).getTopAbs();
        Location bottom = area.getPlotAbs(PlotId.of(10, 10)).getBottomAbs();
        int max = top.getX() - bottom.getX();

        // The first one is the corner that was treated as no home
        int[][] positions = {{0, 0}, {max, 0}, {0, max}, {max, max}, {0, 5}, {5, 0}, {20, 20}};
        for (int[] position : positions) {
            Plot plot = claim();
            BlockLoc home = new BlockLoc(position[0], 70, position[1], 90, 20);
            plot.setHome(home);
            check("Home at " + position[0] + "," + position[1], plot, at(plot, home));
        }

        Plot underground = claim();
        underground.setHome(new BlockLoc(0, -10, 0, 90, 20));
        Location corner = underground.getBottomAbs();
        int surface = world.getHighestBlockYAt(corner.getX(), corner.getZ());
        check("Underground home in the corner", underground, at(underground, new BlockLoc(0, surface + 1, 0, 90, 20)));

        Plot unset = claim();
        check("No home", unset, unset.getDefaultHomeSynchronous(true));

        Plot removed = claim();
        removed.setHome(new BlockLoc(0, 70, 0));
        removed.setHome(null);
        check("Removed home", removed, removed.getDefaultHomeSynchronous(true));

        // Members have to use home.default, even if home.nonmembers is different
        Plot member = claim();
        BlockLoc defaultHome = area.defaultHome();
        BlockLoc memberHome = new BlockLoc(3, 66, 3, 90, 0);
        setDefaultHome(memberHome);
        check("Different home for non-members", member, at(member, memberHome));
        setDefaultHome(defaultHome);

        CompletableFuture.allOf(results.toArray(CompletableFuture[]::new)).thenRun(() -> {
            long failed = results.stream().filter(result -> !result.join()).count();
            getLogger().info("Result: " + results.size() + " checked, " + failed + " failed");
        });
        return true;
    }

    private Plot claim() {
        PlotId id = PlotId.of(nextPlot++, 10);
        Plot plot = area.getPlotAbs(id);
        if (!plot.hasOwner()) {
            plot.getPlotModificationManager().create(new UUID(0, 1), false);
        }
        plot = area.getPlotAbs(id);
        plot.setHome(null);
        return plot;
    }

    private Location at(Plot plot, BlockLoc home) {
        Location bottom = plot.getBottomAbs();
        return Location.at(
                bottom.getWorldName(), bottom.getX() + home.getX(), home.getY(), bottom.getZ() + home.getZ(),
                home.getYaw(), home.getPitch()
        );
    }

    private void check(String name, Plot plot, Location expected) {
        results.add(CompletableFuture.completedFuture(compare(name + " (sync)", expected, plot.getHomeSynchronous())));
        CompletableFuture<Location> home = new CompletableFuture<>();
        plot.getHome(home::complete);
        results.add(home.thenApply(actual -> compare(name + " (async)", expected, actual)));
    }

    private boolean compare(String name, Location expected, Location actual) {
        if (expected.equals(actual)) {
            getLogger().info(name + ": correct");
            return true;
        }
        getLogger().warning(name + ": expected " + expected + " but got " + actual);
        return false;
    }

    // There is no API to change it without editing the worlds.yml
    private void setDefaultHome(BlockLoc home) {
        try {
            Method method = PlotArea.class.getDeclaredMethod("setDefaultHome", BlockLoc.class);
            method.setAccessible(true);
            method.invoke(area, home);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

}
