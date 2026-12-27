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

import com.plotsquared.core.configuration.Settings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

class CaptionUtilityTest {

    @Test
    @DisplayName("Parse the default click event actions")
    void parseDefaults() {
        Assertions.assertEquals(
                EnumSet.allOf(ClickEvent.Action.class),
                CaptionUtility.parseClickActions(Settings.Chat.CLICK_EVENT_ACTIONS_TO_REMOVE)
        );
    }

    @Test
    @DisplayName("Parse lowercase click event actions")
    void parseLowercase() {
        Assertions.assertEquals(
                EnumSet.allOf(ClickEvent.Action.class),
                CaptionUtility.parseClickActions(Settings.Chat.CLICK_EVENT_ACTIONS_TO_REMOVE.stream()
                        .map(name -> name.toLowerCase(Locale.ROOT))
                        .toList())
        );
    }

    @Test
    @DisplayName("Skip unknown and duplicate click event actions")
    void skipUnknownAndDuplicates() {
        Assertions.assertEquals(
                Set.of(ClickEvent.Action.RUN_COMMAND),
                CaptionUtility.parseClickActions(List.of("unknown", "run_command", "RUN_COMMAND", ""))
        );
    }

    @Test
    @DisplayName("Don't remove any click events if no actions are configured")
    void emptyActions() {
        final Component component = Component.text("Hello").clickEvent(ClickEvent.runCommand("/plot"));
        final ComponentTransform transform = new ClickStripTransform(CaptionUtility.parseClickActions(List.of()));
        Assertions.assertEquals(component, transform.transform(component));
    }

}
