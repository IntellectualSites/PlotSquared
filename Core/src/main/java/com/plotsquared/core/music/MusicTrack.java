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
package com.plotsquared.core.music;

import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.List;

/**
 * A track that can be played on a plot.
 *
 * @param id          Unique ID of the track, this is the value stored in the music flag
 * @param sound       Key of the sound event that is played to the client
 * @param name        MiniMessage display name shown in the jukebox menu
 * @param description MiniMessage lore lines shown in the jukebox menu
 * @param icon        ID of the item representing the track in the jukebox menu
 * @since TODO
 */
public record MusicTrack(
        @NonNull String id,
        @NonNull String sound,
        @NonNull String name,
        @NonNull List<String> description,
        @NonNull String icon
) {

    public MusicTrack {
        description = List.copyOf(description);
    }

}
