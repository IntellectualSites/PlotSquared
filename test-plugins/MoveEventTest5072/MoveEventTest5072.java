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
import com.google.common.eventbus.Subscribe;
import com.plotsquared.core.PlotAPI;
import com.plotsquared.core.PlotSquared;
import com.plotsquared.core.command.Condense;
import com.plotsquared.core.events.PlotMoveEvent;
import com.plotsquared.core.events.Result;
import com.plotsquared.core.events.post.PostPlotMoveEvent;
import com.plotsquared.core.plot.Plot;
import com.plotsquared.core.plot.PlotArea;
import com.plotsquared.core.plot.PlotId;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class MoveEventTest5072 extends JavaPlugin {

    // The first destination of every plot, before it's changed by this plugin
    private final Map<PlotId, PlotId> moveEvents = new HashMap<>();
    private final Map<PlotId, PlotId> postMoveEvents = new HashMap<>();
    private PlotArea area;
    private int checked;
    private int failed;

    @Override
    public void onEnable() {
        new PlotAPI().registerListener(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        area = PlotSquared.get().getPlotAreaManager().getPlotAreaByString(args[0]);
        for (int x = 10; x <= 20; x += 2) {
            claim(PlotId.of(x, 0));
        }
        List<CompletableFuture<Void>> merges = new ArrayList<>();
        for (int x = 10; x <= 16; x += 3) {
            List<PlotId> ids = List.of(PlotId.of(x, 10), PlotId.of(x + 1, 10));
            ids.forEach(this::claim);
            CompletableFuture<Void> merge = new CompletableFuture<>();
            area.mergePlots(ids, true, () -> merge.complete(null));
            merges.add(merge);
        }
        getLogger().info("Claimed " + area.getPlots().size() + " plots");
        CompletableFuture.allOf(merges.toArray(CompletableFuture[]::new))
                .thenRun(() -> Bukkit.getScheduler().runTask(this, this::condense));
        return true;
    }

    private void claim(PlotId id) {
        area.getPlotAbs(id).getPlotModificationManager().create(new UUID(0, 1), false);
    }

    private void condense() {
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "plot condense " + area.getWorldName() + " start 4");
        Bukkit.getScheduler().runTaskTimer(this, task -> {
            if (!Condense.TASK) {
                task.cancel();
                checkAll();
            }
        }, 20, 20);
    }

    private void checkAll() {
        checkMoved(PlotId.of(10, 0), moveEvents.get(PlotId.of(10, 0)), 1);
        checkMoved(PlotId.of(10, 10), moveEvents.get(PlotId.of(10, 10)), 2);
        checkSkipped(PlotId.of(12, 0), 1);
        checkSkipped(PlotId.of(13, 10), 2);
        checkMoved(PlotId.of(14, 0), PlotId.of(3, 3), 1);
        checkMoved(PlotId.of(16, 10), PlotId.of(-3, -3), 2);
        checkSkipped(PlotId.of(16, 0), 1);
        checkSkipped(PlotId.of(18, 0), 1);
        checkMoved(PlotId.of(20, 0), moveEvents.get(PlotId.of(20, 0)), 1);
        getLogger().info("Result: " + checked + " checked, " + failed + " failed");
    }

    private void checkMoved(PlotId id, PlotId destination, int size) {
        check(id, "moved to " + destination, destination != null
                && destination.equals(postMoveEvents.get(id))
                && area.getOwnedPlotAbs(id) == null
                && hasSize(destination, size));
    }

    private void checkSkipped(PlotId id, int size) {
        check(id, "skipped", moveEvents.containsKey(id) && !postMoveEvents.containsKey(id) && hasSize(id, size));
    }

    private boolean hasSize(PlotId id, int size) {
        Plot plot = area.getOwnedPlotAbs(id);
        return plot != null && plot.getConnectedPlots().size() == size;
    }

    private void check(PlotId id, String expected, boolean correct) {
        checked++;
        if (correct) {
            getLogger().info(id + ": correct, " + expected);
        } else {
            failed++;
            getLogger().warning(id + ": should be " + expected);
        }
    }

    @Subscribe
    public void onMove(PlotMoveEvent event) {
        PlotId id = event.getPlot().getId();
        getLogger().info("PlotMoveEvent " + id + " -> " + event.destination().getId());
        moveEvents.put(id, event.destination().getId());
        switch (id.toString()) {
            case "12;0", "13;10" -> event.setEventResult(Result.DENY);
            case "14;0" -> event.setDestination(3, 3);
            case "16;10" -> event.setDestination(-3, -3);
            case "16;0" -> event.setDestination(30, 30); // Outside the radius
            case "18;0" -> claim(event.destination().getId());
            case "20;0" -> throw new IllegalStateException("Test");
        }
    }

    @Subscribe
    public void onPostMove(PostPlotMoveEvent event) {
        getLogger().info("PostPlotMoveEvent " + event.oldPlot() + " -> " + event.getPlot().getId()
                + ", merged plots: " + event.getPlot().getConnectedPlots().size());
        postMoveEvents.put(event.oldPlot(), event.getPlot().getId());
    }

}
