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

import com.plotsquared.core.configuration.caption.TranslatableCaption;
import com.plotsquared.core.permissions.Permission;
import com.plotsquared.core.player.PlotPlayer;
import com.plotsquared.core.plot.Plot;
import com.plotsquared.core.plot.PlotArea;
import com.plotsquared.core.util.EconHandler;
import com.plotsquared.core.util.PlotExpression;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.checkerframework.checker.nullness.qual.NonNull;

/**
 * Handles the prices of commands that are configured in the {@code economy.prices} section of a {@link PlotArea}.
 */
final class CommandPrice {

    private CommandPrice() {
    }

    /**
     * Get the price a player has to pay. The amount of plots merged together is passed to the configured price expression.
     *
     * @param econHandler the economy handler
     * @param player      the player executing the command
     * @param plot        the plot the command is executed on
     * @param key         the key in the price section
     * @return the price, or {@code 0} if the player doesn't have to pay
     */
    static double get(
            final @NonNull EconHandler econHandler,
            final @NonNull PlotPlayer<?> player,
            final @NonNull Plot plot,
            final @NonNull String key
    ) {
        final PlotArea area = plot.getArea();
        if (area == null || !econHandler.isEnabled(area) || player.hasPermission(Permission.PERMISSION_ADMIN_BYPASS_ECON)) {
            return 0d;
        }
        final PlotExpression expression = area.getPrices().get(key);
        return expression == null ? 0d : Math.max(0d, expression.evaluate(plot.getConnectedPlots().size()));
    }

    /**
     * Check if a player can afford the price, and notify them if they can't.
     *
     * @return {@code true} if the player can afford the price
     */
    static boolean checkAffordable(
            final @NonNull EconHandler econHandler,
            final @NonNull PlotPlayer<?> player,
            final double price
    ) {
        if (price <= 0d) {
            return true;
        }
        final double balance = econHandler.getMoney(player);
        if (balance >= price) {
            return true;
        }
        player.sendMessage(
                TranslatableCaption.of("economy.cannot_afford_command"),
                TagResolver.builder()
                        .tag("money", Tag.inserting(Component.text(econHandler.format(price))))
                        .tag("balance", Tag.inserting(Component.text(econHandler.format(balance))))
                        .build()
        );
        return false;
    }

    /**
     * Withdraw the price from the player's balance and notify them. Does nothing if there is nothing to pay.
     */
    static void withdraw(
            final @NonNull EconHandler econHandler,
            final @NonNull PlotPlayer<?> player,
            final double price
    ) {
        if (price <= 0d) {
            return;
        }
        econHandler.withdrawMoney(player, price);
        player.sendMessage(
                TranslatableCaption.of("economy.removed_balance"),
                TagResolver.resolver("money", Tag.inserting(Component.text(econHandler.format(price))))
        );
    }

}
