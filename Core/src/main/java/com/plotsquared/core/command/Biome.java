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
package com.plotsquared.core.command;

import com.google.inject.Inject;
import com.plotsquared.core.configuration.caption.StaticCaption;
import com.plotsquared.core.configuration.caption.TranslatableCaption;
import com.plotsquared.core.player.PlotPlayer;
import com.plotsquared.core.plot.Plot;
import com.plotsquared.core.plot.world.SinglePlotArea;
import com.plotsquared.core.util.ComponentHelper;
import com.plotsquared.core.util.EconHandler;
import com.sk89q.worldedit.command.util.SuggestionHelper;
import com.sk89q.worldedit.world.biome.BiomeType;
import com.sk89q.worldedit.world.biome.BiomeTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.stream.Collectors;

@CommandDeclaration(command = "setbiome",
        permission = "plots.set.biome",
        usage = "/plot biome [biome]",
        aliases = {"biome", "sb", "setb", "b"},
        category = CommandCategory.APPEARANCE,
        requiredType = RequiredType.NONE)
public class Biome extends SetCommand {

    private final EconHandler econHandler;

    @Inject
    public Biome(final @NonNull EconHandler econHandler) {
        this.econHandler = econHandler;
    }

    @Override
    public boolean set(final PlotPlayer<?> player, final Plot plot, final String value) {
        BiomeType biome = null;
        try {
            biome = BiomeTypes.get(value.toLowerCase());
        } catch (final Exception ignore) {
        }
        final double price = CommandPrice.get(this.econHandler, player, plot, "biome");
        if (biome == null) {
            String separator = TranslatableCaption.of("blocklist.block_list_separator").getComponent(player);
            player.sendMessage(TranslatableCaption.of("biome.need_biome"));
            player.sendMessage(
                    StaticCaption.of(
                            TranslatableCaption.of("commandconfig.subcommand_set_options_header_only").getComponent(player)
                                    + BiomeType.REGISTRY.values().stream()
                                    .map(type -> type.getId().replace("minecraft:", ""))
                                    .sorted()
                                    .map(name -> "<biome:'" + name + "'>")
                                    .collect(Collectors.joining(separator))
                    ),
                    TagResolver.resolver("biome", (arguments, context) -> {
                        final String name = arguments.popOr("Missing biome").value();
                        final String command = "/plot biome " + name;
                        return Tag.selfClosingInserting(price > 0d
                                ? ComponentHelper.suggestCommand(Component.text(name), command)
                                : ComponentHelper.runCommand(Component.text(name), command));
                    })
            );
            return false;
        }
        if (plot.getRunning() > 0) {
            player.sendMessage(TranslatableCaption.of("errors.wait_for_timer"));
            return false;
        }
        if (plot.getArea() instanceof SinglePlotArea) {
            player.sendMessage(TranslatableCaption.of("schematics.schematic_too_large"));
            return false;
        }
        if (!CommandPrice.checkAffordable(this.econHandler, player, price)) {
            return false;
        }
        CommandPrice.withdraw(this.econHandler, player, price);
        plot.addRunning();
        plot.getPlotModificationManager().setBiome(biome, () -> {
            plot.removeRunning();
            player.sendMessage(
                    TranslatableCaption.of("biome.biome_set_to"),
                    TagResolver.resolver("value", Tag.inserting(Component.text(value.toLowerCase())))
            );
        });
        return true;
    }

    @Override
    public Collection<Command> tab(final PlotPlayer<?> player, final String[] args, final boolean space) {
        if (isPastFirstArgument(args, space)) {
            return Collections.emptyList();
        }
        return SuggestionHelper.getNamespacedRegistrySuggestions(BiomeType.REGISTRY, args[0])
                .map(value -> value.toLowerCase(Locale.ENGLISH).replace("minecraft:", ""))
                .filter(value -> value.startsWith(args[0].toLowerCase(Locale.ENGLISH)))
                .map(value -> new Command(null, false, value, "", RequiredType.NONE, null) {
                }).collect(Collectors.toList());
    }

}
