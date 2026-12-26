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

import com.plotsquared.core.configuration.caption.TranslatableCaption;
import com.plotsquared.core.plot.flag.FlagParseException;
import com.plotsquared.core.plot.flag.types.IntegerFlag;
import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.Collection;
import java.util.List;

/**
 * Volume of the music played by the {@link MusicFlag}, in percent.
 *
 * @since TODO
 */
public class MusicVolumeFlag extends IntegerFlag<MusicVolumeFlag> {

    public static final MusicVolumeFlag MUSIC_VOLUME_FULL = new MusicVolumeFlag(100);

    protected MusicVolumeFlag(final int value) {
        super(value, 0, 100, TranslatableCaption.of("flags.flag_description_music_volume"));
    }

    @Override
    public MusicVolumeFlag parse(@NonNull String input) throws FlagParseException {
        try {
            return super.parse(input);
        } catch (final FlagParseException e) {
            throw new FlagParseException(this, input, TranslatableCaption.of("flags.flag_error_music_volume"));
        }
    }

    @Override
    public MusicVolumeFlag merge(@NonNull Integer newValue) {
        return flagOf(Math.min(getValue(), newValue));
    }

    @Override
    public String getExample() {
        return "50";
    }

    @Override
    public Collection<String> getTabCompletions() {
        return List.of("0", "25", "50", "75", "100");
    }

    @Override
    protected MusicVolumeFlag flagOf(@NonNull Integer value) {
        return new MusicVolumeFlag(value);
    }

}
