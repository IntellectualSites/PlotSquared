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
package com.plotsquared.core.configuration.caption;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.EnumSet;
import java.util.Set;

final class ClickStripTransform implements ComponentTransform {

    private final Set<ClickEvent.@NonNull Action> actionsToStrip;

    public ClickStripTransform(final Set<ClickEvent.@NonNull Action> actionsToStrip) {
        this.actionsToStrip = EnumSet.noneOf(ClickEvent.Action.class);
        this.actionsToStrip.addAll(actionsToStrip);
    }

    @Override
    public @NonNull Component transform(@NonNull final Component original) {
        var clickEvent = original.clickEvent();
        if (clickEvent == null || !actionsToStrip.contains(clickEvent.action())) {
            return original;
        }
        return original.clickEvent(null); // remove it
    }

}
