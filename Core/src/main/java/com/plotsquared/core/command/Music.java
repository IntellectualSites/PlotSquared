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

import com.google.inject.Inject;
import com.plotsquared.core.configuration.caption.TranslatableCaption;
import com.plotsquared.core.events.PlotFlagAddEvent;
import com.plotsquared.core.events.PlotFlagRemoveEvent;
import com.plotsquared.core.events.Result;
import com.plotsquared.core.music.MusicManager;
import com.plotsquared.core.music.MusicTrack;
import com.plotsquared.core.permissions.Permission;
import com.plotsquared.core.player.PlotPlayer;
import com.plotsquared.core.plot.Plot;
import com.plotsquared.core.plot.PlotInventory;
import com.plotsquared.core.plot.PlotItemStack;
import com.plotsquared.core.plot.flag.PlotFlag;
import com.plotsquared.core.plot.flag.implementations.MusicFlag;
import com.plotsquared.core.util.EventDispatcher;
import com.plotsquared.core.util.InventoryUtil;
import com.plotsquared.core.util.ItemUtil;
import com.plotsquared.core.util.task.TaskManager;
import com.plotsquared.core.util.task.TaskTime;
import com.sk89q.worldedit.world.item.ItemType;
import com.sk89q.worldedit.world.item.ItemTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.checkerframework.checker.nullness.qual.NonNull;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@CommandDeclaration(command = "music",
        permission = "plots.music",
        usage = "/plot music",
        category = CommandCategory.APPEARANCE,
        requiredType = RequiredType.PLAYER)
public class Music extends SubCommand {

    private static final int ROW_SIZE = 9;
    private static final int MAX_ROWS = 6;

    private final InventoryUtil inventoryUtil;
    private final EventDispatcher eventDispatcher;
    private final MusicManager musicManager;

    // Keep javax.annotation.Nullable here: Guice reads it at runtime and the Checker Framework is not part of the plugin jar
    @Inject
    public Music(
            final @Nullable InventoryUtil inventoryUtil,
            final @NonNull EventDispatcher eventDispatcher,
            final @NonNull MusicManager musicManager
    ) {
        this.inventoryUtil = inventoryUtil;
        this.eventDispatcher = eventDispatcher;
        this.musicManager = musicManager;
    }

    @Override
    public boolean onCommand(PlotPlayer<?> player, String[] args) {
        final Plot plot = player.getCurrentPlot();
        if (plot == null) {
            player.sendMessage(TranslatableCaption.of("errors.not_in_plot"));
            return false;
        }
        if (!plot.hasOwner()) {
            player.sendMessage(TranslatableCaption.of("info.plot_unowned"));
            return false;
        }
        if (!plot.isAdded(player.getUUID()) && !player.hasPermission(Permission.PERMISSION_ADMIN_MUSIC_OTHER)) {
            player.sendMessage(
                    TranslatableCaption.of("permission.no_permission"),
                    TagResolver.resolver(
                            "node",
                            Tag.inserting(Permission.PERMISSION_ADMIN_MUSIC_OTHER)
                    )
            );
            return true;
        }
        openMenu(player, plot, getAvailableTracks(), 0);
        return true;
    }

    /**
     * Get the menu item for each track, leaving out music discs that don't exist in the current version
     */
    private Map<MusicTrack, ItemType> getAvailableTracks() {
        final Map<MusicTrack, ItemType> tracks = new LinkedHashMap<>();
        for (final MusicTrack track : this.musicManager.getMenuTracks()) {
            ItemType icon = ItemUtil.get(track.icon());
            if (icon == null || icon == ItemTypes.AIR) {
                if (track.icon().contains("music_disc_")) {
                    continue;
                }
                icon = ItemTypes.JUKEBOX;
            }
            tracks.put(track, icon);
        }
        return tracks;
    }

    private void openMenu(final PlotPlayer<?> player, final Plot plot, final Map<MusicTrack, ItemType> tracks, final int page) {
        final boolean paginated = tracks.size() + 1 > MAX_ROWS * ROW_SIZE;
        final int pageSize = paginated ? (MAX_ROWS - 1) * ROW_SIZE : tracks.size();
        final int rows = paginated ? MAX_ROWS : (int) Math.ceil((tracks.size() + 1) / (double) ROW_SIZE);
        final int buttonRow = (MAX_ROWS - 1) * ROW_SIZE;
        final int previousSlot = paginated && page > 0 ? buttonRow : -1;
        final int nextSlot = paginated && (page + 1) * pageSize < tracks.size() ? buttonRow + ROW_SIZE - 1 : -1;
        final int cancelSlot = paginated ? buttonRow + ROW_SIZE / 2 : tracks.size();
        final List<MusicTrack> pageTracks = tracks.keySet().stream().skip((long) page * pageSize).limit(pageSize).toList();

        final PlotInventory inv = new PlotInventory(
                this.inventoryUtil,
                player,
                rows,
                TranslatableCaption.of("plotjukebox.jukebox_header").getComponent(player)
        ) {
            @Override
            public boolean onClick(int index) {
                if (getItem(index) == null) {
                    return true;
                }
                if (index == previousSlot || index == nextSlot) {
                    final int newPage = index == nextSlot ? page + 1 : page - 1;
                    TaskManager.runTaskLater(() -> openMenu(player, plot, tracks, newPage), TaskTime.ticks(1L));
                } else if (index == cancelSlot) {
                    removeMusic(player, plot);
                } else {
                    setMusic(player, plot, pageTracks.get(index));
                }
                return false;
            }
        };

        final String clickToPlay = TranslatableCaption.of("plotjukebox.click_to_play").getComponent(player);
        for (int slot = 0; slot < pageTracks.size(); slot++) {
            final MusicTrack track = pageTracks.get(slot);
            final List<String> lore = new ArrayList<>(track.description());
            lore.add(clickToPlay);
            inv.setItem(slot, new PlotItemStack(tracks.get(track), 1, track.name(), lore.toArray(new String[0])));
        }

        inv.setItem(cancelSlot, new PlotItemStack(
                ItemTypes.BEDROCK,
                1,
                TranslatableCaption.of("plotjukebox.cancel_music").getComponent(player),
                TranslatableCaption.of("plotjukebox.reset_music").getComponent(player)
        ));
        if (previousSlot != -1) {
            inv.setItem(previousSlot, new PlotItemStack(
                    ItemTypes.ARROW, 1, TranslatableCaption.of("plotjukebox.previous_page").getComponent(player)));
        }
        if (nextSlot != -1) {
            inv.setItem(nextSlot, new PlotItemStack(
                    ItemTypes.ARROW, 1, TranslatableCaption.of("plotjukebox.next_page").getComponent(player)));
        }

        inv.openInventory();
    }

    private void removeMusic(final PlotPlayer<?> player, final Plot plot) {
        final PlotFlagRemoveEvent event = this.eventDispatcher.callFlagRemove(
                plot.getFlagContainer().getFlag(MusicFlag.class), plot);
        if (event.getEventResult() == Result.DENY) {
            player.sendMessage(
                    TranslatableCaption.of("events.event_denied"),
                    TagResolver.resolver("value", Tag.inserting(Component.text("Music removal")))
            );
            return;
        }
        plot.removeFlag(event.getFlag());
        player.sendMessage(
                TranslatableCaption.of("flag.flag_removed"),
                TagResolver.builder()
                        .tag("flag", Tag.inserting(Component.text("music")))
                        .tag("value", Tag.inserting(Component.text("music_disc")))
                        .build()
        );
    }

    private void setMusic(final PlotPlayer<?> player, final Plot plot, final MusicTrack track) {
        final PlotFlag<?, ?> plotFlag = plot.getFlagContainer().getFlag(MusicFlag.class).createFlagInstance(track.id());
        final PlotFlagAddEvent event = this.eventDispatcher.callFlagAdd(plotFlag, plot);
        if (event.getEventResult() == Result.DENY) {
            player.sendMessage(
                    TranslatableCaption.of("events.event_denied"),
                    TagResolver.resolver("value", Tag.inserting(Component.text("Music addition")))
            );
            return;
        }
        plot.setFlag(event.getFlag());
        player.sendMessage(
                TranslatableCaption.of("flag.flag_added"),
                TagResolver.builder()
                        .tag("flag", Tag.inserting(Component.text("music")))
                        .tag("value", Tag.inserting(Component.text(event.getFlag().getValue().toString())))
                        .build()
        );
    }

}
