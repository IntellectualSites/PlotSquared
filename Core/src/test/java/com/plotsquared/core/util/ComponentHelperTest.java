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

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ComponentHelperTest {

    @Test
    void placeholdersAreNotPutIntoTheChatBox() {
        Assertions.assertEquals("/plot add ", ComponentHelper.stripPlaceholders("/plot add <player | *>"));
        Assertions.assertEquals("/plot inbox public delete ", ComponentHelper.stripPlaceholders("/plot inbox public delete <index>"));
        Assertions.assertEquals("/plot target ", ComponentHelper.stripPlaceholders("/plot target <<X;Z> | nearest>"));
        Assertions.assertEquals("/plot load ", ComponentHelper.stripPlaceholders("/plot load #"));
        Assertions.assertEquals("/plot ", ComponentHelper.stripPlaceholders("/plot save|load"));
        Assertions.assertEquals("/plot claim", ComponentHelper.stripPlaceholders("/plot claim"));
    }

    @Test
    void suggestedUsageDoesNotRunTheCommand() {
        Component component = ComponentHelper.suggestCommand("/plot delete");
        Assertions.assertEquals(ClickEvent.suggestCommand("/plot delete"), component.clickEvent());
    }

    @Test
    void clickSurvivesSerialization() {
        // help categories and comments are serialized before they are sent
        String serialized = MiniMessage.miniMessage().serialize(ComponentHelper.runCommand("/plot help all"));
        Component component = MiniMessage.miniMessage().deserialize(serialized);
        Assertions.assertEquals(ClickEvent.runCommand("/plot help all"), component.clickEvent());
    }

}
