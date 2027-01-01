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

import com.plotsquared.core.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MusicManagerTest {

    private static final Map<String, String> SONGS = Map.of(
            "minecraft:ward", "minecraft:music_disc.ward",
            "minecraft:13", "minecraft:music_disc.13",
            "minecraft:cat", "mypack:replaced_cat",
            "mypack:song", "mypack:music.song"
    );

    private static MusicManager.State load(final String yaml) throws Exception {
        final YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return MusicManager.createState(config, SONGS);
    }

    @Test
    void defaultsSurviveSavingAndLoading() throws Exception {
        final YamlConfiguration config = new YamlConfiguration();
        assertTrue(MusicManager.applyDefaults(config));
        final YamlConfiguration loaded = new YamlConfiguration();
        loaded.loadFromString(config.saveToString());
        assertFalse(MusicManager.applyDefaults(loaded));

        assertEquals(22, MusicManager.createState(loaded, Map.of()).tracks().size());

        // Discs unknown to the server are left out
        final MusicManager.State state = MusicManager.createState(loaded, SONGS);
        assertEquals(3, state.tracks().size());
        assertEquals("mypack:song", state.menu().get(3).id());
        assertEquals(Optional.of("minecraft:music_disc_ward"), state.findKnownId("ward"));
        assertEquals(Optional.of("minecraft:music_disc_ward"), state.findKnownId("minecraft:music_disc_ward"));
        assertEquals(Optional.of("minecraft:music_disc.13"), state.getSound("minecraft:music_disc_13"));
        assertEquals(Optional.of("mypack:replaced_cat"), state.getSound("minecraft:music_disc_cat"));
    }

    @Test
    void keepsUnreadableFile(@TempDir final Path directory) throws Exception {
        final Path file = directory.resolve("music.yml");
        assertNotNull(MusicManager.loadConfig(file.toFile()));

        final String content = "tracks:\n- id: my_song\n  name: <gold>Artist: Title</gold>\n";
        Files.writeString(file, content);
        assertNull(MusicManager.loadConfig(file.toFile()));
        assertEquals(content, Files.readString(file));
    }

    @Test
    void loadsCustomTracks() throws Exception {
        final MusicManager.State state = load("""
                datapack-songs:
                  show-in-menu: false
                tracks:
                - id: My_Song
                  sound: mypack:my_song
                  name: <red>Song</red>
                  description: single line
                  icon: note_block
                - id: mypack:other
                - id: mypack:song
                - id: in valid
                - name: no id
                """);
        assertEquals(3, state.menu().size());
        final MusicTrack track = state.menu().get(0);
        assertEquals("my_song", track.id());
        assertEquals("<red>Song</red>", track.name());
        assertEquals("single line", track.description().get(0));
        assertEquals("note_block", track.icon());
        assertEquals(Optional.of("mypack:my_song"), state.getSound("my_song"));
        assertEquals(Optional.of("mypack:other"), state.getSound("mypack:other"));
        assertEquals(Optional.of("mypack:music.song"), state.getSound("mypack:song"));
    }

    @Test
    void resolvesVanillaSongsWithoutNamespace() throws Exception {
        final MusicManager.State state = load("""
                tracks:
                - id: ward
                - id: 13
                - id: minecraft:cat
                """);
        assertEquals(Optional.of("ward"), state.findKnownId("ward"));
        assertEquals(Optional.of("minecraft:music_disc.ward"), state.getSound("ward"));
        assertEquals(Optional.of("minecraft:music_disc.13"), state.getSound("13"));
        assertEquals(Optional.of("mypack:replaced_cat"), state.getSound("minecraft:cat"));
    }

    @Test
    void resolvesUnlistedMusic() throws Exception {
        final MusicManager.State state = load("tracks: []");
        assertEquals(1, state.menu().size());
        assertEquals(Optional.of("mypack:song"), state.findSong("mypack:song"));
        assertEquals(Optional.of("minecraft:ward"), state.findSong("ward"));
        assertEquals(Optional.of("minecraft:music_disc.ward"), state.getSound("minecraft:music_disc_ward"));
        assertEquals(Optional.empty(), state.getSound("minecraft:air"));
        assertEquals(Optional.empty(), state.getSound("removed_track"));
    }

}
