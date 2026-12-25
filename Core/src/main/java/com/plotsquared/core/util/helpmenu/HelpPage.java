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
package com.plotsquared.core.util.helpmenu;

import com.plotsquared.core.command.CommandCategory;
import com.plotsquared.core.configuration.caption.StaticCaption;
import com.plotsquared.core.configuration.caption.TranslatableCaption;
import com.plotsquared.core.player.PlotPlayer;
import com.plotsquared.core.util.ComponentHelper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HelpPage {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private final List<HelpObject> helpObjects;
    private final TagResolver pageHeaderResolver;
    private final String baseCommand;
    private final int currentPage;
    private final int maxPages;

    public HelpPage(CommandCategory category, int currentPage, int maxPages) {
        this.helpObjects = new ArrayList<>();
        this.baseCommand = "/plot help " + (category == null ? "all" : category.name().toLowerCase(Locale.ENGLISH));
        this.currentPage = currentPage;
        this.maxPages = maxPages;
        this.pageHeaderResolver = TagResolver.builder()
                .tag("category", Tag.inserting(Component.text(category == null ? "ALL" : category.name())))
                .tag("current", Tag.inserting(Component.text(currentPage + 1)))
                .tag("max", Tag.inserting(Component.text(maxPages + 1)))
                .build();
    }

    public void render(PlotPlayer<?> player) {
        if (this.helpObjects.size() < 1) {
            player.sendMessage(TranslatableCaption.of("help.no_permission"));
        } else {
            TagResolver contentResolver = TagResolver.builder()
                    .tag("header", Tag.inserting(TranslatableCaption.of("help.help_header").toComponent(player)))
                    .tag("page_header", Tag.inserting(MINI_MESSAGE.deserialize(
                            TranslatableCaption.of("help.help_page_header").getComponent(player),
                            pageHeaderResolver
                    )))
                    .tag("help_objects", Tag.inserting(ComponentHelper.join(this.helpObjects, Component.text("\n"))))
                    .tag("footer", Tag.inserting(TranslatableCaption.of("help.help_footer").toComponent(player)))
                    .tag("navigation", Tag.inserting(buildNavigation(player)))
                    .build();
            player.sendMessage(
                    StaticCaption.of("<header>\n<page_header>\n<help_objects>\n<navigation><footer>"),
                    contentResolver
            );
        }
    }

    /**
     * Builds the line with the clickable links to the previous and next page.
     *
     * @param player the player to build the navigation for
     * @return the navigation including a trailing line break, or an empty component if there is only one page
     * @since TODO
     */
    private Component buildNavigation(PlotPlayer<?> player) {
        if (this.maxPages == 0) {
            return Component.empty();
        }
        int previous = Math.max(this.currentPage, 1);
        int next = Math.min(this.currentPage + 2, this.maxPages + 1);
        return Component.text()
                .append(TranslatableCaption.of("list.page_turn").toComponent(
                        player, TagResolver.builder()
                                .tag("command1", Tag.preProcessParsed(this.baseCommand + " " + previous))
                                .tag("command2", Tag.preProcessParsed(this.baseCommand + " " + next))
                                .tag("clickable", Tag.inserting(TranslatableCaption.of("list.clickable").toComponent(player)))
                                .build()
                ))
                .append(Component.newline())
                .build();
    }

    public void addHelpItem(HelpObject object) {
        this.helpObjects.add(object);
    }

}
