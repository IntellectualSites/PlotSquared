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

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.bukkit.JukeboxSong;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Provides access to the jukebox song registry.
 */
public final class JukeboxSongUtil {

    private static final Logger LOGGER = LogManager.getLogger("PlotSquared/" + JukeboxSongUtil.class.getSimpleName());

    private JukeboxSongUtil() {
    }

    /**
     * Get all registered songs
     *
     * @return map of the song keys to the key of their sound
     */
    public static @NonNull Map<String, String> getSongs() {
        final Map<String, String> songs = new TreeMap<>();
        final List<String> guessed = new ArrayList<>();
        for (final JukeboxSong song : Registry.JUKEBOX_SONG) {
            final NamespacedKey key = song.getKey();
            String sound;
            try {
                sound = getSound(song);
            } catch (final ReflectiveOperationException | RuntimeException e) {
                // Follow the naming scheme of the vanilla songs
                sound = key.getNamespace() + ":music_disc." + key.getKey();
                if (!key.getNamespace().equals(NamespacedKey.MINECRAFT)) {
                    guessed.add(key.toString());
                }
            }
            songs.put(key.toString(), sound);
        }
        if (!guessed.isEmpty()) {
            LOGGER.warn(
                    "Could not determine the sounds of the jukebox songs {}, assuming '<namespace>:music_disc.<name>'. If this is "
                            + "wrong, add the songs to the music.yml and specify their sound.", guessed
            );
        }
        return songs;
    }

    /**
     * There is no API for the sound of a song that works across all supported versions and with sounds only defined inline in
     * the data pack (which is the usual case, as data packs can't register sound events).
     */
    private static @NonNull String getSound(final @NonNull JukeboxSong song) throws ReflectiveOperationException {
        final Object soundEvent = invoke(invoke(invoke(song, "getHandle"), "soundEvent"), "value");
        return invoke(soundEvent, "location").toString();
    }

    private static @NonNull Object invoke(final @NonNull Object target, final @NonNull String method) throws
            ReflectiveOperationException {
        final var handle = target.getClass().getMethod(method);
        handle.setAccessible(true);
        return handle.invoke(target);
    }

}
