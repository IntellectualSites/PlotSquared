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

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.plotsquared.core.PlotSquared;
import com.plotsquared.core.configuration.InvalidConfigurationException;
import com.plotsquared.core.configuration.file.YamlConfiguration;
import com.plotsquared.core.util.ItemUtil;
import com.sk89q.worldedit.world.item.ItemType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Manages the music that can be played on plots. Tracks are configured in {@code config/music.yml}, and are complemented by
 * the jukebox songs known to the server (which includes songs added by data packs).
 *
 * @since TODO
 */
@Singleton
public class MusicManager {

    private static final Logger LOGGER = LogManager.getLogger("PlotSquared/" + MusicManager.class.getSimpleName());

    private static final String MINECRAFT_NAMESPACE = "minecraft:";
    private static final String DISC_PREFIX = "music_disc_";
    private static final Pattern VALID_ID = Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_./-]+");
    private static final List<String> DEFAULT_DISCS = List.of(
            "13", "cat", "blocks", "chirp", "far", "mall", "mellohi", "stal", "strad", "ward", "11", "wait", "otherside",
            "pigstep", "5", "relic", "creator", "creator_music_box", "precipice", "tears", "lava_chicken", "bounce"
    );
    private static final String HEADER = """
            Configure the music available in the `/plot music` menu and the `music` flag.
            Use `/plot reload` to apply changes made to this file.

            tracks: The tracks shown in the menu, in this order. Every track supports the following options:
              id: Unique ID of the track, used as the value of the `music` flag.
                  Either a music disc, a jukebox song or any ID of your choice.
              sound: Optional. The sound to play, e.g. `mypack:my_song` for a sound of your resource pack.
                     If missing, the sound of the music disc or jukebox song is used, otherwise the ID itself.
              name: Optional. The name of the item in the menu, supports MiniMessage.
              description: Optional. A list of lines shown below the name, supports MiniMessage.
              icon: Optional. The item shown in the menu. Defaults to the music disc, or a jukebox for other tracks.

            datapack-songs: Jukebox songs added by data packs.
              show-in-menu: Whether to add songs which are not listed in `tracks` to the end of the menu.
              icon: The item shown in the menu for those songs.

            Example of a custom track:
            - id: my_song
              sound: mypack:my_song
              name: <gold>My Song</gold>
              description:
              - <gray>by Me</gray>
              icon: note_block""";

    private volatile State state;

    /**
     * Create a new music manager and load the {@code music.yml}
     */
    @Inject
    public MusicManager() {
        reload();
    }

    /**
     * Get the sound event key of a music disc item
     *
     * @param discId ID of the music disc item, e.g. {@code minecraft:music_disc_ward}
     * @return the key of the sound, e.g. {@code minecraft:music_disc.ward}
     */
    public static @NonNull String getDiscSound(final @NonNull String discId) {
        return discId.replace(DISC_PREFIX, "music_disc.");
    }

    /**
     * (Re)load the {@code music.yml} and the jukebox songs of the server
     */
    public final void reload() {
        final File folder = new File(PlotSquared.platform().getDirectory(), "config");
        if (!folder.exists() && !folder.mkdirs()) {
            LOGGER.error("Failed to create the {} folder. Please create it manually", folder);
        }
        final File file = new File(folder, "music.yml");
        YamlConfiguration config = loadConfig(file);
        final boolean readable = config != null;
        if (!readable) {
            if (this.state != null) {
                LOGGER.error("Keeping the previously loaded music until the music.yml is fixed");
                return;
            }
            LOGGER.error("Using the default music until the music.yml is fixed");
            config = new YamlConfiguration();
        }
        // Never write to a file that could not be read, as this would discard the tracks configured in it
        if (applyDefaults(config) && readable) {
            try {
                config.save(file);
            } catch (final IOException e) {
                LOGGER.error("Failed to save default values to music.yml", e);
            }
        }
        this.state = createState(config, PlotSquared.platform().jukeboxSongs());
    }

    /**
     * Load the given file without modifying it
     *
     * @param file File to load
     * @return the configuration, empty if the file does not exist, or {@code null} if the file can't be read
     * @since TODO
     */
    static @Nullable YamlConfiguration loadConfig(final @NonNull File file) {
        final YamlConfiguration config = new YamlConfiguration();
        if (file.exists()) {
            try {
                config.load(file);
            } catch (final IOException | InvalidConfigurationException e) {
                LOGGER.error("Failed to read {}", file, e);
                return null;
            }
        }
        return config;
    }

    static boolean applyDefaults(final @NonNull YamlConfiguration config) {
        boolean changed = false;
        if (!config.contains("datapack-songs.show-in-menu")) {
            config.set("datapack-songs.show-in-menu", true);
            changed = true;
        }
        if (!config.contains("datapack-songs.icon")) {
            config.set("datapack-songs.icon", "jukebox");
            changed = true;
        }
        if (!config.contains("tracks")) {
            final List<Map<String, Object>> tracks = new ArrayList<>();
            for (final String disc : DEFAULT_DISCS) {
                final Map<String, Object> track = new LinkedHashMap<>();
                track.put("id", DISC_PREFIX + disc);
                track.put("name", "<gold>" + DISC_PREFIX + disc + "</gold>");
                track.put("icon", DISC_PREFIX + disc);
                tracks.add(track);
            }
            config.set("tracks", tracks);
            changed = true;
        }
        if (changed) {
            config.options().header(HEADER);
        }
        return changed;
    }

    static @NonNull State createState(final @NonNull YamlConfiguration config, final @NonNull Map<String, String> songs) {
        final Map<String, MusicTrack> tracks = new LinkedHashMap<>();
        for (final Map<?, ?> map : config.getMapList("tracks")) {
            final Object rawId = map.get("id");
            final String id = rawId == null ? "" : canonicalId(rawId.toString());
            if (!VALID_ID.matcher(id).matches()) {
                LOGGER.error("Skipping track with missing or invalid id in music.yml: {}", map);
                continue;
            }
            final Object rawSound = map.get("sound");
            if (rawSound == null && isDisc(id) && !songs.isEmpty() && !songs.containsKey(discSong(id))) {
                continue;
            }
            final String sound = rawSound == null ? defaultSound(id, songs) : rawSound.toString().toLowerCase(Locale.ENGLISH);
            if (!VALID_ID.matcher(sound).matches()) {
                LOGGER.error("Skipping track '{}' in music.yml, as its sound is invalid: {}", id, sound);
                continue;
            }
            final Object name = map.get("name");
            final Object icon = map.get("icon");
            final MusicTrack track = new MusicTrack(
                    id,
                    sound,
                    name == null ? "<gold>" + shortId(id) + "</gold>" : name.toString(),
                    toLines(map.get("description")),
                    icon == null ? (isDisc(id) ? id : "jukebox") : icon.toString()
            );
            if (tracks.putIfAbsent(id, track) != null) {
                LOGGER.error("Skipping duplicate track '{}' in music.yml", id);
            }
        }

        final Set<String> sounds = tracks.values().stream().map(MusicTrack::sound).collect(Collectors.toSet());
        final List<String> unlisted = songs.entrySet().stream()
                .filter(song -> song.getKey().startsWith(MINECRAFT_NAMESPACE) && !sounds.contains(song.getValue()))
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
        if (!unlisted.isEmpty()) {
            LOGGER.info("The following vanilla songs are not listed in music.yml and won't show up in the menu: {}", unlisted);
        }

        final List<MusicTrack> menu = new ArrayList<>(tracks.values());
        if (config.getBoolean("datapack-songs.show-in-menu", true)) {
            final String icon = config.getString("datapack-songs.icon", "jukebox");
            songs.forEach((song, sound) -> {
                // Vanilla songs are part of the default configuration, don't re-add them if they were removed on purpose
                if (!song.startsWith(MINECRAFT_NAMESPACE) && !tracks.containsKey(song)) {
                    menu.add(new MusicTrack(song, sound, "<gold>" + song + "</gold>", List.of(), icon));
                }
            });
        }
        return new State(Map.copyOf(tracks), List.copyOf(menu), Map.copyOf(songs));
    }

    private static @NonNull List<String> toLines(final Object description) {
        if (description == null) {
            return List.of();
        }
        if (description instanceof final Collection<?> lines) {
            return lines.stream().map(String::valueOf).toList();
        }
        return List.of(description.toString());
    }

    private static boolean isDisc(final @NonNull String id) {
        return id.startsWith(MINECRAFT_NAMESPACE + DISC_PREFIX);
    }

    private static @NonNull String shortId(final @NonNull String id) {
        return isDisc(id) ? id.substring(MINECRAFT_NAMESPACE.length()) : id;
    }

    /**
     * Music discs are always stored with their namespace, all other IDs are left as they are
     */
    private static @NonNull String canonicalId(final @NonNull String id) {
        final String lowerCase = id.trim().toLowerCase(Locale.ENGLISH);
        return lowerCase.startsWith(DISC_PREFIX) ? MINECRAFT_NAMESPACE + lowerCase : lowerCase;
    }

    private static @NonNull String defaultSound(final @NonNull String id, final @NonNull Map<String, String> songs) {
        if (isDisc(id)) {
            // Prefer the registered song, as data packs are able to replace the vanilla ones
            return songs.getOrDefault(discSong(id), getDiscSound(id));
        }
        return songs.getOrDefault(id.contains(":") ? id : MINECRAFT_NAMESPACE + id, id);
    }

    /**
     * Get the key of the jukebox song belonging to a music disc
     *
     * @since TODO
     */
    private static @NonNull String discSong(final @NonNull String discId) {
        return MINECRAFT_NAMESPACE + discId.substring(MINECRAFT_NAMESPACE.length() + DISC_PREFIX.length());
    }

    /**
     * Check if the given string is a well-formed track ID, regardless of whether such a track exists
     *
     * @param id ID to check
     * @return {@code true} if the ID is well-formed
     * @since TODO
     */
    public static boolean isValidId(final @NonNull String id) {
        return VALID_ID.matcher(id).matches();
    }

    /**
     * Get the tracks to display in the jukebox menu
     *
     * @return immutable list of all configured tracks, followed by the songs of data packs (if enabled)
     */
    public @NonNull List<MusicTrack> getMenuTracks() {
        return this.state.menu();
    }

    /**
     * Find the ID of a track based on user input. Besides the ID of a configured track, this accepts music discs
     * (with or without {@code music_disc_} prefix) and jukebox songs.
     *
     * @param input User input
     * @return The normalized ID to be used as the value of the music flag, or an empty optional if there is no such track
     */
    public @NonNull Optional<String> findId(final @NonNull String input) {
        final Optional<String> known = this.state.findKnownId(input);
        if (known.isPresent()) {
            return known;
        }
        // Discs which are not part of the configuration
        final String id = canonicalId(input);
        if (!VALID_ID.matcher(id).matches()) {
            return Optional.empty();
        }
        final ItemType disc = ItemUtil.get(id.contains(DISC_PREFIX) ? id : DISC_PREFIX + id);
        if (disc != null && disc.getId().contains(DISC_PREFIX)) {
            return Optional.of(disc.getId());
        }
        return this.state.findSong(id);
    }

    /**
     * Get the sound to play for a value of the music flag
     *
     * @param id Track ID, as returned by {@link #findId(String)}
     * @return Key of the sound, or an empty optional if the track does not exist (anymore)
     */
    public @NonNull Optional<String> getSound(final @NonNull String id) {
        return this.state.getSound(id);
    }

    /**
     * Get the IDs to suggest for the music flag
     *
     * @return track IDs
     */
    public @NonNull Collection<String> getSuggestions() {
        return getMenuTracks().stream().map(track -> shortId(track.id())).toList();
    }

    record State(Map<String, MusicTrack> tracks, List<MusicTrack> menu, Map<String, String> songs) {

        @NonNull Optional<String> findKnownId(final @NonNull String input) {
            final String id = canonicalId(input);
            if (this.tracks.containsKey(id)) {
                return Optional.of(id);
            }
            final String disc = canonicalId(DISC_PREFIX + id);
            return this.tracks.containsKey(disc) ? Optional.of(disc) : Optional.empty();
        }

        @NonNull Optional<String> findSong(final @NonNull String id) {
            final String song = id.contains(":") ? id : MINECRAFT_NAMESPACE + id;
            return this.songs.containsKey(song) ? Optional.of(song) : Optional.empty();
        }

        @NonNull Optional<String> getSound(final @NonNull String id) {
            final MusicTrack track = this.tracks.get(id);
            if (track != null) {
                return Optional.of(track.sound());
            }
            if (isDisc(id) || this.songs.containsKey(id)) {
                return Optional.of(defaultSound(id, this.songs));
            }
            return Optional.empty();
        }

    }

}
