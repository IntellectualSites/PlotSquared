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

import com.plotsquared.core.PlotSquared;
import com.plotsquared.core.configuration.caption.StaticCaption;
import com.plotsquared.core.configuration.caption.TranslatableCaption;
import com.plotsquared.core.permissions.Permission;
import com.plotsquared.core.player.PlotPlayer;
import com.plotsquared.core.plot.Plot;
import com.plotsquared.core.plot.comment.CommentInbox;
import com.plotsquared.core.plot.comment.CommentManager;
import com.plotsquared.core.plot.comment.PlotComment;
import com.plotsquared.core.util.ComponentHelper;
import com.plotsquared.core.util.StringMan;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@CommandDeclaration(command = "comment",
        aliases = {"msg"},
        category = CommandCategory.CHAT,
        requiredType = RequiredType.PLAYER,
        permission = "plots.comment")
public class Comment extends SubCommand {

    @Override
    public boolean onCommand(PlotPlayer<?> player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(
                    TranslatableCaption.of("comment.comment_syntax"),
                    TagResolver.builder()
                            .tag("command", Tag.selfClosingInserting(ComponentHelper.suggestCommand("/plot comment [X;Z]")))
                            .tag("list", Tag.inserting(Component.text(String.join("|", writableInboxes(player)))))
                            .build()
            );
            return false;
        }

        // Attempt to extract a plot out of the first argument
        Plot plot = null;
        if (!CommentManager.inboxes.containsKey(args[0].toLowerCase(Locale.ENGLISH))) {
            plot = Plot.getPlotFromString(player, args[0], false);
        }

        int index;
        if (plot == null) {
            index = 1;
            plot = player.getLocation().getPlotAbs();
        } else {
            if (args.length < 3) {
                player.sendMessage(
                        TranslatableCaption.of("comment.comment_syntax"),
                        TagResolver.builder()
                                .tag("command", Tag.selfClosingInserting(ComponentHelper.suggestCommand("/plot comment [X;Z]")))
                                .tag("list", Tag.inserting(Component.text(String.join("|", writableInboxes(player)))))
                                .build()
                );
                return false;
            }
            index = 2;
        }

        CommentInbox inbox = CommentManager.inboxes.get(args[index - 1].toLowerCase());
        if (inbox == null) {
            player.sendMessage(
                    TranslatableCaption.of("comment.comment_syntax"),
                    TagResolver.builder()
                            .tag("command", Tag.selfClosingInserting(ComponentHelper.suggestCommand("/plot comment [X;Z]")))
                            .tag("list", Tag.inserting(Component.text(String.join("|", writableInboxes(player)))))
                            .build()
            );
            return false;
        }

        if (!inbox.canWrite(plot, player)) {
            player.sendMessage(TranslatableCaption.of("comment.no_perm_inbox"));
            return false;
        }

        if (plot == null) {
            player.sendMessage(TranslatableCaption.of("comment.no_plot_inbox"));
            return false;
        }

        String message = StringMan.join(Arrays.copyOfRange(args, index, args.length), " ");
        PlotComment comment =
                new PlotComment(player.getLocation().getWorldName(), plot.getId(), message,
                        player.getName(), inbox.toString(), System.currentTimeMillis()
                );
        boolean result = inbox.addComment(plot, comment);
        if (!result) {
            player.sendMessage(TranslatableCaption.of("comment.no_plot_inbox"));
            player.sendMessage(
                    TranslatableCaption.of("comment.comment_syntax"),
                    TagResolver.builder()
                            .tag("command", Tag.selfClosingInserting(ComponentHelper.suggestCommand("/plot comment [X;Z]")))
                            .tag("list", Tag.inserting(Component.text(String.join("|", writableInboxes(player)))))
                            .build()
            );
            return false;
        }

        for (final PlotPlayer<?> pp : PlotSquared.platform().playerManager().getPlayers()) {
            if (pp.getAttribute("chatspy") && pp.hasPermission(Permission.PERMISSION_ADMIN_COMMANDS_CHATSPY)) {
                pp.sendMessage(StaticCaption.of("/plot comment " + StringMan.join(args, " ")));
            }
        }

        player.sendMessage(TranslatableCaption.of("comment.comment_added"));
        return true;
    }

    /**
     * Get the inboxes the player has the permission to write to
     *
     * @param player the player to check
     * @return the sorted names of the inboxes
     * @since 7.7.1
     */
    private static List<String> writableInboxes(final PlotPlayer<?> player) {
        return CommentManager.inboxes.keySet().stream()
                .filter(inbox -> player.hasPermission("plots.inbox.write." + inbox))
                .sorted()
                .toList();
    }

    @Override
    public Collection<Command> tab(final PlotPlayer<?> player, final String[] args, final boolean space) {
        // A trailing space is either passed as an empty last argument or, by the async tab completion, only indicated by "space"
        final int completedArgs = space ? args.length : args.length - 1;
        if (completedArgs > 0) {
            return Collections.emptyList();
        }
        final String input = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        return writableInboxes(player).stream()
                .filter(inbox -> inbox.startsWith(input))
                .map(inbox -> new Command(null, true, inbox, "", RequiredType.PLAYER, CommandCategory.CHAT) {
                })
                .collect(Collectors.toCollection(LinkedList::new));
    }

}
