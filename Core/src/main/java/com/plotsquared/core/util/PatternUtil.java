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
import com.sk89q.worldedit.world.block.BlockType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.checkerframework.checker.nullness.qual.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;

public class PatternUtil {

    private static final java.util.regex.Pattern WEIGHT_PREFIX = java.util.regex.Pattern.compile("^[0-9]+(\\.[0-9]*)?%");
    /**
     * A single block with optional random-state prefix, block states and trailing data. Deliberately strict: separators in
     * unexpected places may be interpreted differently by WorldEdit or FAWE and could hide further materials.
     */
    private static final java.util.regex.Pattern SINGLE_BLOCK = java.util.regex.Pattern.compile(
            "\\*?([a-z0-9_.:/-]+)(?:\\[[^\\[\\]{}&\"']*])?(?:[|{][^,&]*)?");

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
     * Extracts permission key(s) from a single pattern entry.
     * For regular blocks, strips a leading percentage weight, the random-state prefix ({@code *}), the {@code minecraft:}
     * namespace, block states and trailing block data, then returns a singleton list.
     * For block categories (entries starting with {@code ##}), resolves the category to its
     * constituent block identifiers so that individual block permissions apply correctly.
     * For example, {@code "30%minecraft:oak_stairs[facing=north]"} returns {@code ["oak_stairs"]}
     * and {@code "##wool"} returns the ids of all wool block types.
     * <p>
     * Entries that cannot be reduced to a single block (e.g. grouped patterns) are returned as-is, so that they are only
     * permitted by a wildcard permission. The result is only empty if the entry itself is blank.
     *
     * @param blockEntry a single pattern entry, as returned by {@link #splitPattern(String)}
     * @return normalised block names suitable as permission keys
     */
    public static List<String> extractPermissionKeys(final @NonNull String blockEntry) {
        final String entry = blockEntry.toLowerCase(Locale.ENGLISH).trim();
        if (entry.isEmpty()) {
            return List.of();
        }
        // Strip percentage weight prefix (e.g. "30%gold_block" -> "gold_block")
        final String key = WEIGHT_PREFIX.matcher(entry).replaceFirst("");
        // Resolve block categories to their constituent block identifiers
        if (key.startsWith("##")) {
            final String categoryId = key.substring(2).replaceAll("[*^|]+", "");
            final BlockCategory category = BlockCategory.REGISTRY.get(categoryId);
            if (category != null) {
                final Set<BlockType> blockTypes = category.getAll();
                if (!blockTypes.isEmpty()) {
                    final List<String> keys = new ArrayList<>(blockTypes.size());
                    for (final BlockType blockType : blockTypes) {
                        keys.add(stripMinecraftNamespace(blockType.getId().toLowerCase(Locale.ENGLISH)));
                    }
                    return keys;
                }
            }
            // Unknown or empty category — return the raw key so the permission check is not silently skipped
            return List.of(key);
        }
        final Matcher matcher = SINGLE_BLOCK.matcher(key);
        if (matcher.matches()) {
            final String id = stripMinecraftNamespace(matcher.group(1));
            if (!id.isEmpty()) {
                return List.of(id);
            }
        }
        return List.of(entry);
    }

    private static String stripMinecraftNamespace(final String id) {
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
     * informs the player about the first missing permission.
     *
     * @param player    the player to check
     * @param component the plot component name
     * @param material  the raw material/pattern string
     * @return {@code true} if the player may use all materials
     * @since TODO
     */
    public static boolean checkMaterialPermissions(
            final @NonNull PlotPlayer<?> player,
            final @NonNull String component,
            final @NonNull String material
    ) {
        final String stub = Permission.PERMISSION_SET_COMPONENT.format(component);
        for (final String blockEntry : splitPattern(material)) {
            for (final String key : extractPermissionKeys(blockEntry)) {
                if (!hasMaterialPermission(player, stub, key)) {
                    player.sendMessage(
                            TranslatableCaption.of("permission.no_permission"),
                            TagResolver.resolver(
                                    "node",
                                    Tag.inserting(Component.text(
                                            Permission.PERMISSION_SET_COMPONENT_VALUE.format(component, key)
                                    ))
                            )
                    );
                    return false;
                }
            }
        }
        return true;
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
