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
package com.plotsquared.core.plot.flag.implementations;

import com.plotsquared.core.PlotSquared;
import com.plotsquared.core.configuration.caption.TranslatableCaption;
import com.plotsquared.core.music.MusicManager;
import com.plotsquared.core.plot.flag.FlagParseException;
import com.plotsquared.core.plot.flag.PlotFlag;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.Collection;

/**
 * Holds the ID of the track played on a plot. Use {@link com.plotsquared.core.music.MusicManager#getSound(String)} to resolve
 * the ID to a sound.
 * <p>
 * The value used to be an {@link com.sk89q.worldedit.world.item.ItemType} and is a {@link String} now, as tracks are no longer
 * limited to music discs.
 */
public class MusicFlag extends PlotFlag<String, MusicFlag> {

    private static final Logger LOGGER = LogManager.getLogger("PlotSquared/" + MusicFlag.class.getSimpleName());
    private static final String NONE = "minecraft:air";

    public static final MusicFlag MUSIC_FLAG_NONE = new MusicFlag(NONE);

    /**
     * Construct a new flag instance.
     *
     * @param value Flag value
     */
    protected MusicFlag(@NonNull String value) {
        super(value, TranslatableCaption.of("flags.flag_category_music"), TranslatableCaption.of("flags.flag_description_music"));
    }

    @Override
    public MusicFlag parse(@NonNull String input) throws FlagParseException {
        if (input.isEmpty() || input.equalsIgnoreCase(NONE)) {
            return MUSIC_FLAG_NONE;
        }
        return PlotSquared.platform().musicManager().findId(input).map(MusicFlag::new).orElseThrow(
                () -> new FlagParseException(this, input, TranslatableCaption.of("flags.flag_error_music")));
    }

    /**
     * Parse a value loaded from the database. In contrast to {@link #parse(String)}, IDs of tracks that currently don't exist
     * are kept, so that the flag works again once the track is added back to the {@code music.yml} or the server.
     *
     * @param value Stored value
     * @return Parsed flag
     * @throws FlagParseException if the value is not a well-formed track ID
     * @since TODO
     */
    public @NonNull MusicFlag parseStored(final @NonNull String value) throws FlagParseException {
        try {
            return parse(value);
        } catch (final FlagParseException e) {
            if (!MusicManager.isValidId(value)) {
                throw e;
            }
            LOGGER.warn("Unknown music track '{}' is used by a plot. No music is played until the track exists again", value);
            return new MusicFlag(value);
        }
    }

    @Override
    public MusicFlag merge(@NonNull String newValue) {
        return newValue.equals(NONE) ? this : new MusicFlag(newValue);
    }

    @Override
    public String toString() {
        return getValue();
    }

    @Override
    public String getExample() {
        return "ward";
    }

    @Override
    public Collection<String> getTabCompletions() {
        return PlotSquared.platform().musicManager().getSuggestions();
    }

    @Override
    protected MusicFlag flagOf(@NonNull String value) {
        return new MusicFlag(value);
    }

}
