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
package com.plotsquared.core.util.task;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * Completion task that is notified through {@link #fail(Throwable)} instead of being run if the preceding work failed.
 *
 * @since TODO
 */
public interface FailableTask extends Runnable {

    /**
     * Wrap an action so that its own failure, and any failure preceding it, is forwarded to the target.
     *
     * @param action action to run
     * @param target task to notify on failure, or null
     * @return the wrapped action, or the unchanged action if the target is not a {@link FailableTask}
     */
    static @NonNull Runnable forwardFailure(final @NonNull Runnable action, final @Nullable Runnable target) {
        if (!(target instanceof FailableTask failable)) {
            return action;
        }
        return new FailableTask() {
            @Override
            public void run() {
                try {
                    action.run();
                } catch (final Throwable throwable) {
                    failable.fail(throwable);
                }
            }

            @Override
            public void fail(final @NonNull Throwable throwable) {
                failable.fail(throwable);
            }
        };
    }

    /**
     * Called instead of {@link #run()} if the preceding work failed. May be called from any thread.
     *
     * @param throwable cause of the failure
     */
    void fail(@NonNull Throwable throwable);

}
