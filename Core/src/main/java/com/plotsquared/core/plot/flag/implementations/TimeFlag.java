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
import com.plotsquared.core.plot.flag.types.LongFlag;
import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

public class TimeFlag extends LongFlag<TimeFlag> {

    public static final TimeFlag TIME_DISABLED = new TimeFlag(Long.MIN_VALUE);

    protected TimeFlag(@NonNull Long value) {
        super(value, TranslatableCaption.of("flags.flag_description_time"));
    }

    @NonNull
    @Override
    protected Long parseNumber(String input) throws FlagParseException {
        return switch (input.toLowerCase(Locale.ENGLISH)) {
            case "day" -> 1000L;
            case "night" -> 13000L;
            default -> super.parseNumber(input);
        };
    }

    @Override
    public Collection<String> getTabCompletions() {
        return List.of("day", "night", "0", "6000", "12000", "18000");
    }

    @Override
    protected TimeFlag flagOf(@NonNull Long value) {
        return new TimeFlag(value);
    }

}
