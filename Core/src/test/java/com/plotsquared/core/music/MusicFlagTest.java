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

import com.plotsquared.core.plot.flag.implementations.MusicFlag;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.extension.platform.PlatformManager;
import com.sk89q.worldedit.world.item.ItemType;
import com.sk89q.worldedit.world.item.ItemTypes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class MusicFlagTest {

    private static final String WARD = "minecraft:music_disc_ward";

    @BeforeAll
    static void registerItems() throws ReflectiveOperationException {
        // Has to happen before ItemTypes is initialized
        for (final String id : List.of("minecraft:air", "minecraft:jukebox", WARD)) {
            if (!ItemType.REGISTRY.keySet().contains(id)) {
                ItemType.REGISTRY.register(id, new ItemType(id));
            }
        }
        // The registry can't be read until a platform is ready, which isn't the case in tests
        final Field initialized = PlatformManager.class.getDeclaredField("initialized");
        initialized.setAccessible(true);
        ((AtomicBoolean) initialized.get(WorldEdit.getInstance().getPlatformManager())).set(true);
    }

    @Test
    void discsKeepTheirItemAsValue() {
        final MusicFlag flag = MusicFlag.ofTrack(WARD);
        final ItemType value = flag.getValue();
        assertEquals(WARD, value.getId());
        assertEquals(WARD, flag.toString());
        // The way other plugins create the flag
        assertEquals(flag, MusicFlag.MUSIC_FLAG_NONE.createFlagInstance(value));
    }

    @Test
    void customTracksKeepTheirId() {
        final MusicFlag flag = MusicFlag.ofTrack("mypack:song");
        assertSame(ItemTypes.JUKEBOX, flag.getValue());
        assertEquals("mypack:song", flag.getTrack());
        // Stored in the database
        assertEquals("mypack:song", flag.toString());
        assertEquals(flag, MusicFlag.ofTrack(flag.toString()));
        assertEquals(flag.hashCode(), MusicFlag.ofTrack(flag.toString()).hashCode());
        assertNotEquals(flag, MusicFlag.ofTrack("mypack:other"));
    }

    @Test
    void discsUnknownToTheServerKeepTheirId() {
        final MusicFlag flag = MusicFlag.ofTrack("minecraft:music_disc_unknown");
        assertSame(ItemTypes.JUKEBOX, flag.getValue());
        assertEquals("minecraft:music_disc_unknown", flag.toString());
    }

    @Test
    void mergeKeepsTheTrack() {
        final MusicFlag disc = MusicFlag.ofTrack(WARD);
        final MusicFlag custom = MusicFlag.ofTrack("mypack:song");
        assertEquals("mypack:song", disc.merge(custom).getTrack());
        assertEquals("mypack:song", custom.merge(MusicFlag.MUSIC_FLAG_NONE).getTrack());
        assertEquals("mypack:song", custom.merge(ItemTypes.AIR).getTrack());
        assertEquals(WARD, custom.merge(disc.getValue()).getTrack());
        assertSame(MusicFlag.MUSIC_FLAG_NONE, MusicFlag.ofTrack("minecraft:air"));
    }

}
