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
package com.plotsquared.core.player;

import com.plotsquared.core.configuration.caption.CaptionMap;
import com.plotsquared.core.configuration.caption.LocalizedCaptionMap;
import com.plotsquared.core.configuration.caption.PerUserLocaleCaptionMap;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlotPlayerLocaleTest {

    private static final CaptionMap CAPTION_MAP = new PerUserLocaleCaptionMap(Stream.of("en", "de", "fi", "pt-BR", "zh-CN", "zh-TW")
            .map(Locale::forLanguageTag)
            .collect(Collectors.toMap(locale -> locale, locale -> new LocalizedCaptionMap(locale, Map.of()))));

    @ParameterizedTest
    @CsvSource({
            "de-de, de", // language without a region
            "de-at, de",
            "pt-br, pt-BR", // exact match
            "zh-cn, zh-CN",
            "zh-tw, zh-TW",
            "pt-pt, en", // only another region is available
            "fil-ph, en", // not Finnish
            "sv-se, en"
    })
    void findsSupportedLocale(final String playerLocale, final String expected) {
        assertEquals(
                Locale.forLanguageTag(expected),
                PlotPlayer.findSupportedLocale(CAPTION_MAP, Locale.forLanguageTag(playerLocale))
        );
    }

}
