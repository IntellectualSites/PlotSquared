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
package com.plotsquared.core.configuration.caption.load;

import com.plotsquared.core.configuration.caption.CaptionMap;
import com.plotsquared.core.configuration.caption.TranslatableCaption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CaptionLoaderTest {

    private static final String NAMESPACE = "test";

    @TempDir
    private Path directory;

    private final List<Locale> requestedLocales = new ArrayList<>();

    private CaptionLoader createLoader() {
        final CaptionLoader loader = CaptionLoader.of(
                Locale.ENGLISH,
                CaptionLoader.patternExtractor(Pattern.compile("messages_(.*)\\.json")),
                locale -> {
                    this.requestedLocales.add(locale);
                    return locale.equals(Locale.ENGLISH) ? Map.of("a", "one", "b", "two") : null;
                },
                NAMESPACE
        );
        this.requestedLocales.clear(); // ignore the initial load of the default locale
        return loader;
    }

    private static String message(final CaptionMap map, final String key) {
        return map.getMessage(TranslatableCaption.of(NAMESPACE, key));
    }

    @Test
    void completeFileDoesNotRequireBundledTranslation() throws IOException {
        final String content = "{\"a\": \"eins\", \"b\": \"zwei\"}";
        final Path file = Files.writeString(this.directory.resolve("messages_de.json"), content);

        final CaptionMap map = createLoader().loadSingle(file);

        assertEquals("eins", message(map, "a"));
        assertEquals("zwei", message(map, "b"));
        assertTrue(this.requestedLocales.isEmpty());
        assertEquals(content, Files.readString(file));
    }

    @Test
    void missingMessagesFallBackToDefaultLocale() throws IOException {
        final Path file = Files.writeString(this.directory.resolve("messages_de.json"), "{\"a\": \"eins\"}");

        final CaptionMap map = createLoader().loadSingle(file);

        assertEquals("eins", message(map, "a"));
        assertEquals("two", message(map, "b"));
        assertEquals(List.of(Locale.GERMAN), this.requestedLocales);
        assertTrue(Files.readString(file).contains("two"));
    }

}
