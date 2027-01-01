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
import com.sk89q.worldedit.world.item.ItemType;
import com.sk89q.worldedit.world.item.ItemTypes;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.Collection;

/**
 * Holds the track played on a plot. Use {@link #getTrack()} to get its ID and
 * {@link com.plotsquared.core.music.MusicManager#getSound(String)} to resolve the ID to a sound.
 * <p>
 * The value of the flag is only an item representing the track: the music disc, {@link ItemTypes#AIR} if there is no music, or
 * {@link ItemTypes#JUKEBOX} for all tracks that are not a music disc.
 */
public class MusicFlag extends PlotFlag<ItemType, MusicFlag> {

    private static final Logger LOGGER = LogManager.getLogger("PlotSquared/" + MusicFlag.class.getSimpleName());
    private static final String NONE = "minecraft:air";
    private static final String DISC_PREFIX = "minecraft:music_disc_";

    public static final MusicFlag MUSIC_FLAG_NONE = new MusicFlag(ItemTypes.AIR);

    private final String track;

    /**
     * Construct a new flag instance.
     *
     * @param value Flag value
     */
    protected MusicFlag(@NonNull ItemType value) {
        this(value, value.getId());
    }

    private MusicFlag(@NonNull ItemType value, @NonNull String track) {
        super(value, TranslatableCaption.of("flags.flag_category_music"), TranslatableCaption.of("flags.flag_description_music"));
        this.track = track;
    }

    /**
     * Create a flag instance for a track
     *
     * @param track Track ID, as returned by {@link MusicManager#findId(String)}
     * @return Flag instance
     * @since TODO
     */
    public static @NonNull MusicFlag ofTrack(final @NonNull String track) {
        if (track.equals(NONE)) {
            return MUSIC_FLAG_NONE;
        }
        final ItemType disc = track.startsWith(DISC_PREFIX) ? ItemTypes.get(track) : null;
        return new MusicFlag(disc == null ? ItemTypes.JUKEBOX : disc, track);
    }

    /**
     * Get the ID of the track
     *
     * @return Track ID, {@code minecraft:air} if there is no music
     * @since TODO
     */
    public @NonNull String getTrack() {
        return this.track;
    }

    @Override
    public MusicFlag parse(@NonNull String input) throws FlagParseException {
        if (input.isEmpty() || input.equalsIgnoreCase(NONE)) {
            return MUSIC_FLAG_NONE;
        }
        return PlotSquared.platform().musicManager().findId(input).map(MusicFlag::ofTrack).orElseThrow(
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
            return ofTrack(value);
        }
    }

    @Override
    public MusicFlag merge(@NonNull ItemType newValue) {
        return merge(flagOf(newValue));
    }

    /**
     * Merge this flag with another one. In contrast to {@link #merge(ItemType)}, this keeps tracks that are not a music disc.
     *
     * @param other Flag to merge with
     * @return The other flag, or this flag if the other one has no music
     * @since TODO
     */
    public @NonNull MusicFlag merge(final @NonNull MusicFlag other) {
        return other.track.equals(NONE) ? this : other;
    }

    @Override
    public String toString() {
        return this.track;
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
    protected MusicFlag flagOf(@NonNull ItemType value) {
        return new MusicFlag(value);
    }

    @Override
    public boolean equals(final Object o) {
        return super.equals(o) && this.track.equals(((MusicFlag) o).track);
    }

    @Override
    public int hashCode() {
        return this.track.hashCode();
    }

}
