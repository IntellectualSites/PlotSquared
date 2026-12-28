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

import com.google.common.base.Preconditions;
import com.plotsquared.core.command.Command;
import com.plotsquared.core.configuration.caption.TranslatableCaption;
import com.plotsquared.core.permissions.Permission;
import com.plotsquared.core.permissions.PermissionHolder;
import com.plotsquared.core.player.PlotPlayer;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.entity.Player;
import com.sk89q.worldedit.extension.input.InputParseException;
import com.sk89q.worldedit.extension.input.ParserContext;
import com.sk89q.worldedit.extension.platform.Actor;
import com.sk89q.worldedit.function.pattern.BlockPattern;
import com.sk89q.worldedit.function.pattern.Pattern;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.world.block.BaseBlock;
import com.sk89q.worldedit.world.block.BlockCategory;
import com.sk89q.worldedit.world.block.BlockState;
import com.sk89q.worldedit.world.block.BlockStateHolder;
import com.sk89q.worldedit.world.block.BlockType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PatternUtil {

    private static final java.util.regex.Pattern WEIGHT_PREFIX = java.util.regex.Pattern.compile("^[0-9]+(\\.[0-9]*)?%");

    public static BaseBlock apply(@NonNull Pattern pattern, int x, int y, int z) {
        Preconditions.checkNotNull(pattern, "Pattern may not be null");
        if (pattern instanceof BlockPattern
                || pattern instanceof BlockState || pattern instanceof BlockType
                || pattern instanceof BaseBlock) {
            return pattern.applyBlock(BlockVector3.ZERO);
        }
        return pattern.applyBlock(BlockVector3.at(x, y, z));
    }

    public static Pattern parse(PlotPlayer<?> plotPlayer, String input) {
        return parse(plotPlayer, input, true);
    }

    public static List<String> getSuggestions(String input) {
        try {
            return WorldEdit.getInstance().getPatternFactory().getSuggestions(input);
        } catch (final Exception ignored) {
        }
        return new ArrayList<>();
    }

    public static Pattern parse(PlotPlayer<?> plotPlayer, String input, boolean allowLegacy) {
        ParserContext context = new ParserContext();
        if (plotPlayer != null) {
            Actor actor = plotPlayer.toActor();
            context.setActor(actor);
            if (actor instanceof Player) {
                context.setWorld(((Player) actor).getWorld());
            }
            context.setSession(WorldEdit.getInstance().getSessionManager().get(actor));
            context.setRestricted(true);
        } else {
            context.setRestricted(false);
        }
        context.setPreferringWildcard(false);
        context.setTryLegacy(allowLegacy);
        try {
            return WorldEdit.getInstance().getPatternFactory().parseFromInput(input, context);
        } catch (InputParseException e) {
            throw new Command.CommandException(
                    TranslatableCaption.of("invalid.not_valid_block"),
                    TagResolver.resolver("value", Tag.inserting(Component.text(e.getMessage())))
            );
        }
    }

    /**
     * Splits a comma-separated block pattern string at top-level commas only,
     * correctly handling block states that contain commas inside brackets.
     * For example, {@code "oak_stairs[facing=north,half=bottom],gold_block"} produces
     * {@code ["oak_stairs[facing=north,half=bottom]", "gold_block"]}.
     *
     * @param material the raw material/pattern string
     * @return list of individual pattern entries
     * @since TODO
     */
    public static List<String> splitPattern(final @NonNull String material) {
        final List<String> parts = new ArrayList<>();
        int depth = 0;
        int start = 0;
        char quote = 0;
        for (int i = 0; i < material.length(); i++) {
            final char c = material.charAt(i);
            if (quote != 0) {
                if (c == '\\') {
                    i++;
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '[' || c == '{') {
                depth++;
            } else if (c == ']' || c == '}') {
                depth--;
            } else if (c == ',' && depth == 0) {
                parts.add(material.substring(start, i));
                start = i + 1;
            }
        }
        parts.add(material.substring(start));
        return parts;
    }

    /**
     * Resolves the blocks a single pattern entry can place, for use as permission keys. The entry is parsed instead of
     * matched by its text, so aliases and player dependent inputs such as {@code hand} return the actual block.
     * Block categories such as {@code ##wool} return all of their blocks.
     *
     * @param parsePlayer the player to parse the entry for, or {@code null} to parse it without a player
     * @param entry       a single pattern entry, as returned by {@link #splitPattern(String)}
     * @return the block ids without the {@code minecraft:} namespace, empty if the blocks cannot be determined
     * @since TODO
     */
    private static List<String> resolveBlocks(final @Nullable PlotPlayer<?> parsePlayer, final @NonNull String entry) {
        // Strip percentage weight prefix (e.g. "30%gold_block" -> "gold_block")
        String input = WEIGHT_PREFIX.matcher(entry).replaceFirst("");
        if (input.startsWith("##")) {
            final BlockCategory category = BlockCategory.REGISTRY.get(
                    input.substring(input.startsWith("##*") ? 3 : 2).toLowerCase(Locale.ENGLISH)
            );
            return category == null ? List.of() : category.getAll().stream().map(PatternUtil::permissionKey).toList();
        }
        // Random states (e.g. "*oak_log") only affect the states, not the block
        if (input.startsWith("*")) {
            input = input.substring(1);
        }
        final Pattern pattern = parse(parsePlayer, input, false);
        if (pattern instanceof BlockStateHolder<?> block) {
            return List.of(permissionKey(block.getBlockType()));
        }
        if (pattern instanceof BlockPattern blockPattern) {
            return List.of(permissionKey(blockPattern.getBlock().getBlockType()));
        }
        return List.of();
    }

    /**
     * Gets the id of a block without the {@code minecraft:} namespace, as used in permissions.
     *
     * @since TODO
     */
    private static String permissionKey(final BlockType blockType) {
        final String id = blockType.getId().toLowerCase(Locale.ENGLISH);
        return id.startsWith("minecraft:") ? id.substring(10) : id;
    }

    /**
     * Checks a single material (or biome) permission. An explicitly negated permission always denies, even if the holder
     * has the wildcard permission or {@link Permission#PERMISSION_ADMIN_SET_UNRESTRICTED}.
     *
     * @param holder the permission holder to check
     * @param stub   the permission without the key, e.g. {@code plots.set.border}
     * @param key    the material or biome key
     * @return {@code true} if the holder may use the material
     * @since TODO
     */
    public static boolean hasMaterialPermission(
            final @NonNull PermissionHolder holder,
            final @NonNull String stub,
            final @NonNull String key
    ) {
        return !holder.isPermissionNegated(stub + "." + key)
                && (holder.hasPermission(Permission.PERMISSION_ADMIN_SET_UNRESTRICTED) || holder.hasKeyedPermission(stub, key));
    }

    /**
     * Checks that a player may use every material of a pattern for the given plot component, and
     * informs the player about the first missing permission. Patterns whose blocks cannot be determined, e.g. patterns
     * depending on the existing blocks or changing the biome, require
     * {@link Permission#PERMISSION_ADMIN_SET_UNRESTRICTED}.
     *
     * @param player      the player to check
     * @param parsePlayer the player the pattern is parsed for, or {@code null} if it is parsed without a player
     * @param component   the plot component name
     * @param material    the raw material/pattern string
     * @return {@code true} if the player may use all materials
     * @since TODO
     */
    public static boolean checkMaterialPermissions(
            final @NonNull PlotPlayer<?> player,
            final @Nullable PlotPlayer<?> parsePlayer,
            final @NonNull String component,
            final @NonNull String material
    ) {
        final String stub = Permission.PERMISSION_SET_COMPONENT.format(component);
        for (final String part : splitPattern(material)) {
            final String entry = part.trim();
            if (entry.isEmpty()) {
                continue;
            }
            final List<String> blocks = resolveBlocks(parsePlayer, entry);
            if (blocks.isEmpty() && !player.hasPermission(Permission.PERMISSION_ADMIN_SET_UNRESTRICTED)) {
                sendNoPermission(player, Permission.PERMISSION_ADMIN_SET_UNRESTRICTED.toString());
                return false;
            }
            for (final String block : blocks) {
                if (!hasMaterialPermission(player, stub, block)) {
                    sendNoPermission(player, Permission.PERMISSION_SET_COMPONENT_VALUE.format(component, block));
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Informs a player about a missing permission.
     *
     * @since TODO
     */
    private static void sendNoPermission(final PlotPlayer<?> player, final String node) {
        player.sendMessage(
                TranslatableCaption.of("permission.no_permission"),
                TagResolver.resolver("node", Tag.inserting(Component.text(node)))
        );
    }

    public static boolean isAir(Pattern pattern) {
        if (pattern instanceof BlockPattern) {
            return ((BlockPattern) pattern).getBlock().getBlockType().getMaterial().isAir();
        }
        if (pattern instanceof BlockState) {
            return ((BlockState) pattern).getBlockType().getMaterial().isAir();
        }
        if (pattern instanceof BlockType) {
            return ((BlockType) pattern).getMaterial().isAir();
        }
        if (pattern instanceof BaseBlock) {
            return ((BaseBlock) pattern).getBlockType().getMaterial().isAir();
        }
        return false;
    }

}
