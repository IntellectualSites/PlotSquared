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
import com.plotsquared.core.events.PlotMoveEvent;
import com.plotsquared.core.events.Result;
import com.plotsquared.core.events.post.PostPlotMoveEvent;
import com.plotsquared.core.plot.PlotArea;
import com.plotsquared.core.plot.PlotId;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.UUID;

public class MoveEventTest5072 extends JavaPlugin {

    @Override
    public void onEnable() {
        new PlotAPI().registerListener(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        PlotArea area = PlotSquared.get().getPlotAreaManager().getPlotAreaByString(args[0]);
        for (int x = 10; x <= 20; x += 2) {
            claim(area, PlotId.of(x, 0));
        }
        // Merged plots
        for (int x = 10; x <= 16; x += 3) {
            List<PlotId> ids = List.of(PlotId.of(x, 10), PlotId.of(x + 1, 10));
            ids.forEach(id -> claim(area, id));
            area.mergePlots(ids, true);
        }
        getLogger().info("Claimed " + area.getPlots().size() + " plots");
        return true;
    }

    private void claim(PlotArea area, PlotId id) {
        area.getPlotAbs(id).getPlotModificationManager().create(new UUID(0, 1), false);
    }

    @Subscribe
    public void onMove(PlotMoveEvent event) {
        String id = event.getPlot().getId().toString();
        getLogger().info("PlotMoveEvent " + id + " -> " + event.destination().getId());
        switch (id) {
            case "12;0", "13;10" -> event.setEventResult(Result.DENY);
            case "14;0" -> event.setDestination(3, 3);
            case "16;10" -> event.setDestination(-3, -3);
            case "16;0" -> event.setDestination(30, 30); // Outside the radius
            case "18;0" -> claim(event.getPlot().getArea(), event.destination().getId());
            case "20;0" -> throw new IllegalStateException("Test");
        }
    }

    @Subscribe
    public void onPostMove(PostPlotMoveEvent event) {
        getLogger().info("PostPlotMoveEvent " + event.oldPlot() + " -> " + event.getPlot().getId()
                + ", merged plots: " + event.getPlot().getConnectedPlots().size());
    }

}
