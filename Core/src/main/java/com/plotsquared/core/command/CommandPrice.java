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

import java.util.function.IntToDoubleFunction;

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
        return get(econHandler, player, plot, key, plot.getConnectedPlots().size(), 1);
    }

    /**
     * Get the price a player has to pay for a command that adds plots to the plot it is executed on. Each added plot is
     * charged separately, passing the amount of plots merged together at that point to the configured price expression.
     *
     * @param econHandler the economy handler
     * @param player      the player executing the command
     * @param plot        the plot the command is executed on
     * @param key         the key in the price section
     * @param plots       the amount of plots merged together before adding any
     * @param added       the amount of plots to pay for
     * @return the price, or {@code 0} if the player doesn't have to pay
     * @since 7.7.0
     */
    static double get(
            final @NonNull EconHandler econHandler,
            final @NonNull PlotPlayer<?> player,
            final @NonNull Plot plot,
            final @NonNull String key,
            final int plots,
            final int added
    ) {
        final PlotArea area = plot.getArea();
        if (area == null || !econHandler.isEnabled(area) || player.hasPermission(Permission.PERMISSION_ADMIN_BYPASS_ECON)) {
            return 0d;
        }
        final PlotExpression expression = area.getPrices().get(key);
        return expression == null ? 0d : sum(expression::evaluate, plots, added);
    }

    /**
     * Sum up the price of adding plots one by one. Prices that aren't positive are free.
     *
     * @param priceFunction calculates the price for the amount of plots merged together
     * @param plots         the amount of plots merged together before adding any
     * @param added         the amount of plots to pay for
     * @return the total price
     * @since 7.7.0
     */
    static double sum(final @NonNull IntToDoubleFunction priceFunction, final int plots, final int added) {
        double total = 0d;
        for (int i = 0; i < added; i++) {
            final double price = priceFunction.applyAsDouble(plots + i);
            if (price > 0d) {
                total += price;
            }
        }
        return total;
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

    /**
     * Return a withdrawn price to the player's balance and notify them. Does nothing if there was nothing to pay.
     */
    static void refund(
            final @NonNull EconHandler econHandler,
            final @NonNull PlotPlayer<?> player,
            final double price
    ) {
        if (price <= 0d) {
            return;
        }
        econHandler.depositMoney(player, price);
        player.sendMessage(
                TranslatableCaption.of("economy.added_balance"),
                TagResolver.resolver("money", Tag.inserting(Component.text(econHandler.format(price))))
        );
    }

}
