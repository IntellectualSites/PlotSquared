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
package com.plotsquared.core.util;

import com.plotsquared.core.configuration.Settings;
import com.plotsquared.core.configuration.caption.LocaleHolder;
import com.plotsquared.core.configuration.caption.TranslatableCaption;
import com.plotsquared.core.player.PlotPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.Collection;
import java.util.List;

/**
 * A utility class for modifying components.
 *
 * @since 7.0.0
 */
public class ComponentHelper {

    private static final List<String> COMMAND_ALIASES = List.of("plot", "plots", "plotsquared", "plotme", "ps", "p2", "p", "2");

    /**
     * Joins multiple {@link Component}s into one final {@link ComponentLike}
     *
     * @param components The components to join
     * @param delimiter  The delimiter to use between the components
     * @return The joined components
     * @since 7.0.0
     */
    public static ComponentLike join(Collection<? extends ComponentLike> components, Component delimiter) {
        return join(components.toArray(ComponentLike[]::new), delimiter);
    }

    /**
     * Joins multiple {@link ComponentLike}s into one final {@link ComponentLike}
     *
     * @param components The components to join
     * @param delimiter  The delimiter to use between the components
     * @return The joined components
     * @since 7.0.0
     */
    public static Component join(ComponentLike[] components, Component delimiter) {
        TextComponent.Builder builder = Component.text();
        for (int i = 0, j = components.length; i < j; i++) {
            if (i > 0) {
                builder.append(delimiter);
            }
            builder.append(components[i]);
        }
        return builder.build();
    }

    /**
     * Joins multiple {@link Component}s with line breaks. Empty components are left out, so messages set to an empty string
     * don't leave an empty line.
     *
     * @param lines The components to join
     * @return The joined components
     * @since 7.7.1
     */
    public static Component joinLines(Collection<? extends Component> lines) {
        return join(
                lines.stream().filter(line -> !line.equals(Component.empty())).toArray(ComponentLike[]::new),
                Component.newline()
        );
    }

    /**
     * Displays a command that is executed when clicked.
     *
     * @param command The command, including the leading slash
     * @return The clickable command
     * @since 7.7.0
     */
    public static Component runCommand(String command) {
        return runCommand(Component.text(command), command);
    }

    /**
     * Executes a command when the given component is clicked. The hover text is defined by the
     * lang key {@code core.command_hover}.
     *
     * @param component The component to make clickable
     * @param command   The command, including the leading slash
     * @return The clickable component
     * @since 7.7.0
     */
    public static Component runCommand(Component component, String command) {
        return runCommand(component, command, commandHoverMessage());
    }

    static Component runCommand(Component component, String command, String hoverMessage) {
        String visibleCommand = visibleCommand(command);
        return component
                .clickEvent(ClickEvent.runCommand(visibleCommand))
                .hoverEvent(commandHover(visibleCommand, hoverMessage));
    }

    /**
     * Displays the usage of a command. Clicking it puts the command into the chat box, without executing it.
     *
     * @param usage The usage of the command, including the leading slash
     * @return The clickable usage
     * @see #suggestCommand(Component, String)
     * @since 7.7.0
     */
    public static Component suggestCommand(String usage) {
        return suggestCommand(Component.text(usage), usage);
    }

    /**
     * Puts a command into the chat box when the given component is clicked, without executing it. Placeholders for arguments,
     * such as {@code <player>} or {@code [page]}, and everything after them are left out.
     *
     * @param component The component to make clickable
     * @param usage     The usage of the command, including the leading slash
     * @return The clickable component
     * @since 7.7.0
     */
    public static Component suggestCommand(Component component, String usage) {
        return suggestCommand(component, usage, commandHoverMessage());
    }

    static Component suggestCommand(Component component, String usage, String hoverMessage) {
        String command = visibleCommand(stripPlaceholders(usage));
        return component
                .clickEvent(ClickEvent.suggestCommand(command))
                .hoverEvent(commandHover(command, hoverMessage));
    }

    /**
     * Builds the text shown when hovering over a clickable command. It can be changed with the lang key
     * {@code core.command_hover} of the default locale.
     *
     * @param command The command to show, including the leading slash
     * @return The hover event, or {@code null} if the message is empty
     * @since 7.7.1
     */
    public static @Nullable HoverEvent<Component> commandHover(String command) {
        return commandHover(command, commandHoverMessage());
    }

    private static @Nullable HoverEvent<Component> commandHover(String command, String hoverMessage) {
        if (hoverMessage.isBlank()) {
            return null;
        }
        return HoverEvent.showText(MiniMessage.miniMessage().deserialize(
                hoverMessage,
                TagResolver.resolver("command", Tag.inserting(Component.text(command)))
        ));
    }

    private static String commandHoverMessage() {
        return TranslatableCaption.of("core.command_hover").getComponent(LocaleHolder.console());
    }

    /**
     * Replaces {@code /plot} with an alias that is visible to players. The client asks for a confirmation when clicking on
     * a command it doesn't know, which are those hidden by {@link Settings.Enabled_Components#TAB_COMPLETED_ALIASES}.
     *
     * @param command The command, including the leading slash
     * @return The command using a visible alias, or the unchanged command if there is none
     * @since 7.7.0
     */
    public static String visibleCommand(String command) {
        if (!command.equals("/plot") && !command.startsWith("/plot ")) {
            return command;
        }
        for (String alias : COMMAND_ALIASES) {
            if (Settings.Enabled_Components.TAB_COMPLETED_ALIASES.contains(alias)) {
                return "/" + alias + command.substring("/plot".length());
            }
        }
        return command;
    }

    /**
     * Builds the navigation with the current page and the clickable links to the previous and next page.
     *
     * @param player      The player to build the navigation for
     * @param baseCommand The command the page number is appended to
     * @param page        The current page, starting at 1
     * @param maxPage     The last page
     * @return The navigation, or an empty component if there is only one page
     * @since 7.7.0
     */
    public static Component pageTurn(PlotPlayer<?> player, String baseCommand, int page, int maxPage) {
        if (maxPage <= 1) {
            return Component.empty();
        }
        return TranslatableCaption.of("list.page_navigation").toComponent(
                player, TagResolver.builder()
                        .tag("previous", Tag.selfClosingInserting(pageLink(player, "list.page_previous", baseCommand, page - 1, maxPage)))
                        .tag("next", Tag.selfClosingInserting(pageLink(player, "list.page_next", baseCommand, page + 1, maxPage)))
                        .tag("cur", Tag.inserting(Component.text(page)))
                        .tag("max", Tag.inserting(Component.text(maxPage)))
                        .build()
        );
    }

    /**
     * Builds the link to a page, which is grayed out if the page doesn't exist.
     *
     * @param player      The player to build the link for
     * @param caption     The key of the text to display
     * @param baseCommand The command the page number is appended to
     * @param page        The page to open, starting at 1
     * @param maxPage     The last page
     * @return The link
     * @since 7.7.1
     */
    private static Component pageLink(PlotPlayer<?> player, String caption, String baseCommand, int page, int maxPage) {
        Component text = TranslatableCaption.of(caption).toComponent(player);
        if (page < 1 || page > maxPage) {
            return text.color(NamedTextColor.DARK_GRAY);
        }
        return text.color(NamedTextColor.GOLD)
                .clickEvent(ClickEvent.runCommand(visibleCommand(baseCommand + " " + page)))
                .hoverEvent(HoverEvent.showText(TranslatableCaption.of("list.page_hover").toComponent(
                        player, TagResolver.resolver("page", Tag.inserting(Component.text(page)))
                )));
    }

    /**
     * Cuts a command usage off at its first placeholder.
     *
     * @param usage The usage of the command
     * @return The part of the usage that can be typed as is
     * @since 7.7.0
     */
    static String stripPlaceholders(String usage) {
        for (int i = 0; i < usage.length(); i++) {
            if ("<[|#".indexOf(usage.charAt(i)) != -1) {
                return usage.substring(0, usage.lastIndexOf(' ', i) + 1);
            }
        }
        return usage;
    }

}
