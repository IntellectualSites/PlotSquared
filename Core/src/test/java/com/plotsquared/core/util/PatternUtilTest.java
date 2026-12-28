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

import com.plotsquared.core.permissions.PermissionHolder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

public class PatternUtilTest {

    private static final String STUB = "plots.set.border";

    @Test
    public void splitsOnlyAtTopLevelCommas() {
        Assertions.assertEquals(List.of("stone"), PatternUtil.splitPattern("stone"));
        Assertions.assertEquals(List.of("30%stone", "70%dirt"), PatternUtil.splitPattern("30%stone,70%dirt"));
        Assertions.assertEquals(
                List.of("oak_stairs[facing=north,half=bottom]", "gold_block"),
                PatternUtil.splitPattern("oak_stairs[facing=north,half=bottom],gold_block")
        );
        Assertions.assertEquals(
                List.of("oak_log{\"tag\":\"[\"}", "diamond_block"),
                PatternUtil.splitPattern("oak_log{\"tag\":\"[\"},diamond_block")
        );
        Assertions.assertEquals(
                List.of("oak_log{\"tag\":\"\\\"[\"}", "diamond_block"),
                PatternUtil.splitPattern("oak_log{\"tag\":\"\\\"[\"},diamond_block")
        );
    }

    @Test
    public void requiresIndividualOrWildcardPermission() {
        Assertions.assertFalse(mayUse(Map.of(STUB, true)));
        Assertions.assertFalse(mayUse(Map.of(STUB + ".stone", true)));
        Assertions.assertTrue(mayUse(Map.of(STUB + ".gold_block", true)));
        Assertions.assertTrue(mayUse(Map.of(STUB + ".*", true)));
        Assertions.assertTrue(mayUse(Map.of("plots.admin.set.unrestricted", true)));
    }

    @Test
    public void negatedPermissionTakesPrecedence() {
        Assertions.assertFalse(mayUse(Map.of(STUB + ".*", true, STUB + ".gold_block", false)));
        Assertions.assertFalse(mayUse(Map.of("plots.admin.set.unrestricted", true, STUB + ".gold_block", false)));
    }

    private static boolean mayUse(final Map<String, Boolean> permissions) {
        return PatternUtil.hasMaterialPermission(new TestHolder(permissions), STUB, "gold_block");
    }

    private record TestHolder(Map<String, Boolean> permissions) implements PermissionHolder {

        @Override
        public boolean hasPermission(final String permission, final boolean notify) {
            return permissions.getOrDefault(permission, false);
        }

        @Override
        public boolean hasPermission(final String world, final String permission) {
            return permissions.getOrDefault(permission, false);
        }

        @Override
        public boolean hasKeyedPermission(final String world, final String permission, final String key) {
            return hasPermission(world, permission + "." + key) || hasPermission(world, permission + ".*");
        }

        @Override
        public boolean isPermissionNegated(final String permission) {
            return !permissions.getOrDefault(permission, true);
        }

    }

}
