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
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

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
    void emptyLinesAreLeftOut() {
        Component empty = MiniMessage.miniMessage().deserialize("");
        Component first = Component.text("first");
        Component second = Component.text("second");
        Assertions.assertEquals(
                ComponentHelper.join(List.of(first, second), Component.newline()),
                ComponentHelper.joinLines(List.of(empty, first, empty, second, empty))
        );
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

    @Test
    void hiddenAliasesAreNotUsed() {
        List<String> aliases = Settings.Enabled_Components.TAB_COMPLETED_ALIASES;
        try {
            Settings.Enabled_Components.TAB_COMPLETED_ALIASES = List.of("plotme", "plot");
            Assertions.assertEquals("/plot list all", ComponentHelper.visibleCommand("/plot list all"));
            Settings.Enabled_Components.TAB_COMPLETED_ALIASES = List.of("custom", "p", "plotme");
            Assertions.assertEquals("/plotme list all", ComponentHelper.visibleCommand("/plot list all"));
            Assertions.assertEquals("/plotme", ComponentHelper.visibleCommand("/plot"));
            Assertions.assertEquals("/plotter", ComponentHelper.visibleCommand("/plotter"));
            Settings.Enabled_Components.TAB_COMPLETED_ALIASES = List.of();
            Assertions.assertEquals("/plot list all", ComponentHelper.visibleCommand("/plot list all"));
        } finally {
            Settings.Enabled_Components.TAB_COMPLETED_ALIASES = aliases;
        }
    }

    @Test
    void textAfterClickablePlaceholderIsNotClickable() {
        Component component = MiniMessage.miniMessage().deserialize(
                "Use <command>. Note",
                TagResolver.resolver("command", Tag.selfClosingInserting(ComponentHelper.runCommand("/plot load")))
        );
        Component command = component.children().get(0);
        Assertions.assertEquals(ClickEvent.runCommand("/plot load"), command.clickEvent());
        Assertions.assertTrue(command.children().isEmpty());
        Assertions.assertNull(component.children().get(1).clickEvent());
    }

}
