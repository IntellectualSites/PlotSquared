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
package com.plotsquared.core.uuid;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletionException;

class UUIDPipelineTest {

    private static final UUIDMapping NOTCH = new UUIDMapping(new UUID(0, 1), "Notch");
    private static final UUIDMapping NOTCH_LOWERCASE = new UUIDMapping(new UUID(0, 2), "notch");
    private static final UUIDMapping JEB = new UUIDMapping(new UUID(0, 3), "jeb_");

    @Test
    void differentCaseIsFoundOnceWithMultipleServices() {
        final UUIDPipeline pipeline = pipeline(new IgnoreCaseService(NOTCH), new IgnoreCaseService(NOTCH));
        Assertions.assertEquals(
                List.of(NOTCH),
                pipeline.getUUIDs(List.of("nOtCh")).join(),
                "a player found by the first service must not be requested from the next one"
        );
    }

    @Test
    void multipleNamesAreCollectedFromDifferentServices() {
        final UUIDPipeline pipeline = pipeline(new IgnoreCaseService(NOTCH), new IgnoreCaseService(NOTCH, JEB));
        Assertions.assertEquals(
                List.of(NOTCH, JEB),
                pipeline.getUUIDs(List.of("NOTCH", "JEB_")).join(),
                "only the missing player must be requested from the next service"
        );
    }

    @Test
    void exactMatchIsPreferred() {
        // In offline mode, names that only differ in case belong to different players
        final UUIDPipeline pipeline = pipeline(new ExactService(NOTCH), new ExactService(NOTCH_LOWERCASE));
        Assertions.assertEquals(
                List.of(NOTCH, NOTCH_LOWERCASE),
                pipeline.getUUIDs(List.of("notch", "Notch")).join(),
                "finding one player must not complete the request for another one with a different case"
        );
    }

    @Test
    void exactMatchFailsIfAnotherPlayerWasFoundBefore() {
        // Some services return the name as requested, so a later exact match may not be the exact name of the player
        final UUIDPipeline pipeline = pipeline(new IgnoreCaseService(NOTCH), new ExactService(NOTCH_LOWERCASE));
        Assertions.assertThrows(
                CompletionException.class,
                () -> pipeline.getUUIDs(List.of("notch")).join(),
                "the request must fail if it's unclear which player is meant"
        );
    }

    @Test
    void correctCaseIsKeptForTheSamePlayer() {
        final UUIDPipeline pipeline = pipeline(
                new IgnoreCaseService(NOTCH),
                new ExactService(new UUIDMapping(NOTCH.uuid(), "notch"))
        );
        Assertions.assertEquals(List.of(NOTCH), pipeline.getUUIDs(List.of("notch")).join(), "the correct case must be kept");
    }

    @Test
    void differentPlayersWithDifferentCaseFail() {
        final UUIDPipeline pipeline = pipeline(new IgnoreCaseService(NOTCH), new IgnoreCaseService(NOTCH_LOWERCASE));
        Assertions.assertThrows(
                CompletionException.class,
                () -> pipeline.getUUIDs(List.of("nOtCh")).join(),
                "the request must fail if it's unclear which player is meant"
        );
    }

    @Test
    void unknownNameFails() {
        final UUIDPipeline pipeline = pipeline(new IgnoreCaseService(NOTCH));
        Assertions.assertThrows(
                CompletionException.class,
                () -> pipeline.getUUIDs(List.of("notch", "jeb_")).join(),
                "the request must fail if a player can't be found"
        );
    }

    private static UUIDPipeline pipeline(final UUIDService... services) {
        final UUIDPipeline pipeline = new UUIDPipeline(Runnable::run) {
            @Override
            public void consume(final @NonNull List<@NonNull UUIDMapping> mappings) {
                // Requires a running platform
            }
        };
        for (final UUIDService service : services) {
            pipeline.registerService(service);
        }
        return pipeline;
    }

    private static class ExactService implements UUIDService {

        private final List<UUIDMapping> players;

        ExactService(final UUIDMapping... players) {
            this.players = List.of(players);
        }

        @Override
        public @NonNull List<@NonNull UUIDMapping> getNames(final @NonNull List<@NonNull UUID> uuids) {
            return Collections.emptyList();
        }

        @Override
        public @NonNull List<@NonNull UUIDMapping> getUUIDs(final @NonNull List<@NonNull String> usernames) {
            final List<UUIDMapping> mappings = new ArrayList<>();
            for (final String username : usernames) {
                for (final UUIDMapping player : this.players) {
                    if (matches(player.username(), username)) {
                        mappings.add(player);
                    }
                }
            }
            return mappings;
        }

        boolean matches(final String name, final String request) {
            return name.equals(request);
        }

    }

    private static class IgnoreCaseService extends ExactService {

        IgnoreCaseService(final UUIDMapping... players) {
            super(players);
        }

        @Override
        boolean matches(final String name, final String request) {
            return name.equalsIgnoreCase(request);
        }

    }

}
