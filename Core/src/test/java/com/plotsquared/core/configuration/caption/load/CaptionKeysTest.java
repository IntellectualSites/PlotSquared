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

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validates that all message keys used in the source code exist in the English source file.
 */
class CaptionKeysTest {

    // relative to the Core project
    private static final List<Path> SOURCES = List.of(Path.of("src/main/java"), Path.of("../Bukkit/src/main/java"));
    private static final Path ENGLISH = Path.of("src/main/resources/lang/messages_en.json");

    /**
     * Also matches {@code ComponentHelper#pageLink}, which takes the key as its second argument.
     */
    private static final Pattern CAPTION = Pattern.compile(
            "(?:TranslatableCaption\\s*\\.\\s*of\\(|pageLink\\(player, )(\"[^\"]*\"(?=,)|[^()]*)");
    private static final Pattern CONCATENATION = Pattern.compile("\"\\s*\\+\\s*\"");
    private static final Pattern LITERAL = Pattern.compile("\"([^\"]*)\"");
    /**
     * A single literal, or a condition that chooses between two of them.
     */
    private static final Pattern CHECKABLE = Pattern.compile("\"[^\"]*\"|[\\w.!]+\\s*\\?\\s*\"[^\"]*\"\\s*:\\s*\"[^\"]*\"");
    /**
     * Calls with a key that is only known at runtime. Only add one if its keys are checked in another way.
     */
    private static final Set<String> COMPUTED = Set.of(
            "CaptionLoader.java: this.namespace, entry.getKey", // keys of a language file
            "Command.java: String.format", // checked by commandDescriptionsExist
            "ComponentHelper.java: caption" // the callers of pageLink are checked
    );

    /**
     * Group 1 is the indentation, which is empty for classes and not empty for the methods of their subcommands.
     */
    private static final Pattern COMMAND = Pattern.compile(
            "^( *)@CommandDeclaration\\([^@]*?\\bcommand\\s*=\\s*\"([^\"]*)\"", Pattern.MULTILINE);

    private static Map<String, String> loadEnglish() throws IOException {
        try (final Reader reader = Files.newBufferedReader(ENGLISH)) {
            return CaptionLoader.loadFromReader(reader);
        }
    }

    private static List<Path> sourceFiles() throws IOException {
        final List<Path> files = new ArrayList<>();
        for (final Path source : SOURCES) {
            try (final Stream<Path> stream = Files.walk(source)) {
                stream.filter(file -> file.toString().endsWith(".java")).sorted().forEach(files::add);
            }
        }
        return files;
    }

    @Test
    void usedKeysExist() throws IOException {
        final Map<String, String> english = loadEnglish();
        final List<String> problems = new ArrayList<>();
        int checked = 0;

        for (final Path file : sourceFiles()) {
            final Matcher call = CAPTION.matcher(Files.readString(file));
            while (call.find()) {
                final String argument = CONCATENATION.matcher(call.group(1)).replaceAll("").strip();
                final String usage = file.getFileName() + ": " + argument;
                if (COMPUTED.contains(usage)) {
                    continue;
                }
                if (!CHECKABLE.matcher(argument).matches()) {
                    problems.add(usage + " is computed, write the key out in full");
                    continue;
                }
                final Matcher literal = LITERAL.matcher(argument);
                while (literal.find()) {
                    checked++;
                    if (!english.containsKey(literal.group(1).toLowerCase(Locale.ENGLISH))) {
                        problems.add(file.getFileName() + ": " + literal.group(1) + " is missing in messages_en.json");
                    }
                }
            }
        }

        assertTrue(problems.isEmpty(), () -> "Invalid message keys:\n" + String.join("\n", problems));
        assertTrue(checked > 0, "No message keys found");
    }

    @Test
    void commandDescriptionsExist() throws IOException {
        final Map<String, String> english = loadEnglish();
        final List<String> problems = new ArrayList<>();
        int checked = 0;

        for (final Path file : sourceFiles()) {
            if (file.endsWith("MainCommand.java")) {
                continue; // the description of the root command is not shown
            }
            final Matcher command = COMMAND.matcher(Files.readString(file));
            String parent = "";
            while (command.find()) {
                final String path;
                if (command.group(1).isEmpty()) {
                    path = command.group(2);
                    parent = path + ".";
                } else {
                    path = parent + command.group(2);
                }
                checked++;
                final String key = "commands.description." + path;
                if (!english.containsKey(key.toLowerCase(Locale.ENGLISH))) {
                    problems.add(file.getFileName() + ": " + key + " is missing in messages_en.json");
                }
            }
        }

        assertTrue(problems.isEmpty(), () -> "Missing command descriptions:\n" + String.join("\n", problems));
        assertTrue(checked > 0, "No commands found");
    }

}
