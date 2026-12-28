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
/**
 * Contains the platform independent representation of players and the meta data stored for them.
 * <p>
 * {@link PlotPlayer} represents an online player, {@link OfflinePlotPlayer} a player that may be offline and
 * {@link ConsolePlayer} the console. Meta data is accessed using the keys in {@link PlayerMetaDataKeys}.
 * </p>
 *
 * @see com.plotsquared.core.PlotAPI#wrapPlayer(java.util.UUID)
 */
package com.plotsquared.core.player;
