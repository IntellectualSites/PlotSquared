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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class CommandPriceTest {

    @Test
    void everyAddedPlotIsCharged() {
        Assertions.assertEquals(300d, CommandPrice.sum(plots -> 100d, 1, 3), "three added plots at a price of 100 must cost 300");
    }

    @Test
    void priceGrowsWithEveryAddedPlot() {
        Assertions.assertEquals(90d, CommandPrice.sum(plots -> plots * 10d, 2, 3), "adding three plots to two must cost 20 + 30 + 40");
    }

    @Test
    void negativeAndInvalidPricesAreFree() {
        Assertions.assertEquals(0d, CommandPrice.sum(plots -> -5d, 1, 2), "a negative price must not give money");
        Assertions.assertEquals(0d, CommandPrice.sum(plots -> Double.NaN, 1, 1), "a price that isn't a number must be free");
    }

}
