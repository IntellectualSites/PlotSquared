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
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.Reader;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validates the translations in {@code src/main/resources/lang} against the English source file.
 */
class BundledTranslationsTest {

    private static final Pattern FILE_NAME = Pattern.compile("messages_(.*)\\.json");
    private static final Pattern TAG = Pattern.compile("<([A-Za-z0-9_.]+)(?=[:>])");
    private static final Pattern UNPARSED_TAG = Pattern.compile("</?[A-Za-z0-9_.]+[:>]");
    /**
     * Tags that only affect the style. Translations may use them differently.
     */
    private static final Set<String> STYLE_TAGS = Set.of(
            "black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple", "gold", "gray", "grey", "dark_gray",
            "dark_grey", "blue", "green", "aqua", "red", "light_purple", "yellow", "white", "bold", "b", "italic", "i", "em",
            "underlined", "u", "strikethrough", "st", "obfuscated", "obf", "reset"
    );

    @TempDir
    private Path directory;

    private static Path langDirectory() throws URISyntaxException {
        return Path.of(BundledTranslationsTest.class.getResource("/lang/messages_en.json").toURI()).getParent();
    }

    private static Map<String, String> load(final Path file) throws IOException {
        try (final Reader reader = Files.newBufferedReader(file)) {
            return CaptionLoader.loadFromReader(reader);
        }
    }

    static List<String> translations() throws IOException, URISyntaxException {
        try (final Stream<Path> files = Files.list(langDirectory())) {
            return files.map(file -> file.getFileName().toString())
                    .filter(name -> !name.equals("messages_en.json"))
                    .sorted()
                    .toList();
        }
    }

    /**
     * Returns all placeholders and interactive tags, such as {@code click}, used in the message.
     */
    private static Set<String> requiredTags(final String message) {
        final Set<String> tags = new TreeSet<>();
        final Matcher matcher = TAG.matcher(message);
        while (matcher.find()) {
            if (!STYLE_TAGS.contains(matcher.group(1))) {
                tags.add(matcher.group(1));
            }
        }
        return tags;
    }

    @ParameterizedTest
    @MethodSource("translations")
    void matchesEnglishSource(final String fileName) throws IOException, URISyntaxException {
        final Map<String, String> english = load(langDirectory().resolve("messages_en.json"));
        final List<String> problems = new ArrayList<>();

        load(langDirectory().resolve(fileName)).forEach((key, message) -> {
            if (!english.containsKey(key)) {
                problems.add(key + ": does not exist in messages_en.json");
            } else if (!requiredTags(english.get(key)).equals(requiredTags(message))) {
                problems.add(key + ": expected the tags " + requiredTags(english.get(key))
                        + " but found " + requiredTags(message));
            }
        });

        assertTrue(problems.isEmpty(), () -> fileName + " has problems:\n" + String.join("\n", problems));
    }

    /**
     * Parses the message with its placeholders replaced by their names.
     */
    private static Component parse(final String message) {
        final TagResolver.Builder placeholders = TagResolver.builder();
        for (final String tag : requiredTags(message)) {
            if (!MiniMessage.miniMessage().tags().has(tag)) {
                placeholders.tag(tag, Tag.preProcessParsed(tag));
            }
        }
        return MiniMessage.miniMessage().deserialize(message, placeholders.build());
    }

    private static boolean hasUnparsedTag(final Component component) {
        return component instanceof TextComponent text && UNPARSED_TAG.matcher(text.content()).find()
                || component.hoverEvent() != null && component.hoverEvent().value() instanceof Component hover
                && hasUnparsedTag(hover)
                || component.children().stream().anyMatch(BundledTranslationsTest::hasUnparsedTag);
    }

    private static Set<String> clickEvents(final Component component) {
        final Set<String> events = new TreeSet<>();
        if (component.clickEvent() != null) {
            events.add(component.clickEvent().toString());
        }
        component.children().forEach(child -> events.addAll(clickEvents(child)));
        return events;
    }

    @ParameterizedTest
    @MethodSource("translations")
    void isParsedLikeEnglishSource(final String fileName) throws IOException, URISyntaxException {
        final Map<String, String> english = load(langDirectory().resolve("messages_en.json"));
        final List<String> problems = new ArrayList<>();

        load(langDirectory().resolve(fileName)).forEach((key, message) -> {
            if (!english.containsKey(key)) {
                return; // reported by matchesEnglishSource
            }
            final Component expected = parse(english.get(key));
            final Component actual = parse(message);
            if (hasUnparsedTag(actual) && !hasUnparsedTag(expected)) {
                problems.add(key + ": contains a tag that is shown as text, check the closing tags: " + message);
            }
            if (!clickEvents(expected).equals(clickEvents(actual))) {
                problems.add(key + ": expected the click events " + clickEvents(expected) + " but found " + clickEvents(actual));
            }
        });

        assertTrue(problems.isEmpty(), () -> fileName + " has problems:\n" + String.join("\n", problems));
    }

    @ParameterizedTest
    @MethodSource("translations")
    void isUsedForItsLocale(final String fileName) throws IOException, URISyntaxException {
        final Matcher matcher = FILE_NAME.matcher(fileName);
        assertTrue(matcher.matches(), fileName);
        assertEquals(matcher.group(1), Locale.forLanguageTag(matcher.group(1)).toLanguageTag(), "Not a valid language tag");
        final CaptionLoader loader = CaptionLoader.of(
                Locale.ENGLISH,
                CaptionLoader.patternExtractor(FILE_NAME),
                DefaultCaptionProvider.forClassLoader(
                        getClass().getClassLoader(),
                        locale -> "lang/messages_" + locale.toLanguageTag() + ".json"
                ),
                "test"
        );

        final CaptionMap captions = loader.loadOrCreateSingle(this.directory.resolve(fileName));

        load(langDirectory().resolve(fileName)).forEach((key, message) ->
                assertEquals(message, captions.getMessage(TranslatableCaption.of("test", key)), key));
        assertEquals(load(langDirectory().resolve("messages_en.json")).size(), captions.getCaptions().size());
    }

    @Test
    void translationsAreBundled() throws IOException, URISyntaxException {
        assertTrue(translations().contains("messages_de.json"));
    }

}
