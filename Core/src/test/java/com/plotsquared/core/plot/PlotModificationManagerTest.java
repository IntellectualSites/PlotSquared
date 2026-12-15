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
package com.plotsquared.core.plot;

import com.google.inject.Injector;
import com.plotsquared.core.PlotPlatform;
import com.plotsquared.core.PlotSquared;
import com.plotsquared.core.location.Direction;
import com.plotsquared.core.permissions.Permission;
import com.plotsquared.core.permissions.PermissionHolder;
import com.plotsquared.core.queue.QueueCoordinator;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Covers the time between a merge marking the roads as part of the plots and the queue replacing them: the plots count
 * as running for exactly that time, and edits on a running plot are refused.
 */
public class PlotModificationManagerTest {

    @Test
    public void chainedCompleteTaskRunsExistingTaskBeforeTheAddedOne() {
        List<String> calls = new ArrayList<>();
        PlotModificationManager.chainCompleteTask(() -> calls.add("existing"), () -> calls.add("added")).run();
        Assertions.assertEquals(List.of("existing", "added"), calls, "both tasks must run, the existing one first");
    }

    @Test
    public void chainedCompleteTaskRunsAddedTaskWithoutExistingTask() {
        List<String> calls = new ArrayList<>();
        PlotModificationManager.chainCompleteTask(null, () -> calls.add("added")).run();
        Assertions.assertEquals(List.of("added"), calls, "the added task must run when no task was set before");
    }

    @Test
    public void chainedCompleteTaskRunsAddedTaskWhenExistingTaskThrows() {
        List<String> calls = new ArrayList<>();
        Runnable chained = PlotModificationManager.chainCompleteTask(() -> {
            throw new IllegalStateException("existing task failed");
        }, () -> calls.add("added"));
        Assertions.assertThrows(IllegalStateException.class, chained::run, "the failure of the existing task must stay visible");
        Assertions.assertEquals(List.of("added"), calls, "the added task must run although the existing one failed");
    }

    @Test
    public void plotsAreRunningAsSoonAsTheyAreMarked() {
        FakeMerge merge = new FakeMerge(2);
        merge.mark();
        Assertions.assertEquals(List.of(1, 1), merge.running(), "every plot of a merge must count as running once it is marked");
    }

    @Test
    public void plotsStayRunningWhileTheQueueIsEnqueuedButNotFinished() {
        FakeMerge merge = new FakeMerge(2);
        merge.enqueue(true);
        Assertions.assertEquals(
                List.of(1, 1),
                merge.running(),
                "plots must stay running until the queue has replaced the roads"
        );
    }

    @Test
    public void plotsAreReleasedWhenTheQueueFinishes() {
        FakeMerge merge = new FakeMerge(2);
        merge.enqueue(true);
        merge.finishQueue();
        Assertions.assertEquals(List.of(0, 0), merge.running(), "plots must not be running any more once the queue has finished");
    }

    @Test
    public void plotsAreReleasedWhenTheCompletionTaskOfTheQueueFails() {
        FakeMerge merge = new FakeMerge(2);
        merge.existingCompleteTask = () -> {
            throw new IllegalStateException("completion task failed");
        };
        merge.enqueue(true);
        Assertions.assertThrows(IllegalStateException.class, merge::finishQueue, "the failure must stay visible");
        Assertions.assertEquals(
                List.of(0, 0),
                merge.running(),
                "plots must not stay running when the completion task of the queue fails"
        );
    }

    @Test
    public void plotsAreReleasedWhenTheQueueDoesNotStart() {
        FakeMerge merge = new FakeMerge(2);
        boolean enqueued = merge.enqueue(false);
        Assertions.assertFalse(enqueued, "a queue that did not start must be reported as not enqueued");
        Assertions.assertEquals(List.of(0, 0), merge.running(), "plots must not stay running when the queue did not start");
    }

    @Test
    public void plotsAreReleasedWhenStartingTheQueueThrows() {
        FakeMerge merge = new FakeMerge(2);
        merge.mark();
        Assertions.assertThrows(
                IllegalStateException.class,
                () -> PlotModificationManager.enqueueOrRelease(() -> {
                    throw new IllegalStateException("queue failed to start");
                }, merge.release),
                "the failure must stay visible"
        );
        Assertions.assertEquals(List.of(0, 0), merge.running(), "plots must not stay running when starting the queue throws");
    }

    @Test
    public void plotsAreReleasedOnlyOnceWhenTheQueueFinishesTwice() {
        FakeMerge merge = new FakeMerge(1);
        // an operation that was already running on the plot before the merge started
        merge.plots.get(0).incrementAndGet();
        merge.enqueue(true);
        merge.finishQueue();
        merge.finishQueue();
        Assertions.assertEquals(
                List.of(1),
                merge.running(),
                "finishing twice must not release the mark of another operation running on the plot"
        );
    }

    @Test
    public void plotsAddedToTheCollectionAfterMarkingAreNotReleased() {
        List<AtomicInteger> plots = new ArrayList<>(List.of(new AtomicInteger()));
        Runnable release = PlotModificationManager.markUntilReleased(
                plots,
                AtomicInteger::incrementAndGet,
                AtomicInteger::decrementAndGet
        );
        AtomicInteger later = new AtomicInteger();
        plots.add(later);
        release.run();
        Assertions.assertEquals(0, later.get(), "a plot that was never marked must not be released");
    }

    @Test
    public void plotsOfAnEnqueuedQueueStayRunningUntilItsCompletionTaskRuns() {
        Plot first = plot();
        Plot second = plot();
        QueueCoordinator queue = queue();
        Mockito.when(queue.enqueue()).thenReturn(true);
        boolean enqueued = PlotModificationManager.enqueueWhileRunning(List.of(first, second), queue);
        Assertions.assertTrue(enqueued, "a queue that started must be reported as enqueued");
        Assertions.assertEquals(
                List.of(1, 1),
                List.of(first.getRunning(), second.getRunning()),
                "every plot must count as running while the queue has not finished"
        );
        queue.getCompleteTask().run();
        Assertions.assertEquals(
                List.of(0, 0),
                List.of(first.getRunning(), second.getRunning()),
                "every plot must be released once the queue has run its completion task"
        );
    }

    @Test
    public void completionTaskSetOnTheQueueBeforeStillRunsWhenTheQueueFinishes() {
        List<String> calls = new ArrayList<>();
        QueueCoordinator queue = queue();
        Mockito.when(queue.enqueue()).thenReturn(true);
        queue.setCompleteTask(() -> calls.add("whenDone"));
        PlotModificationManager.enqueueWhileRunning(List.of(plot()), queue);
        queue.getCompleteTask().run();
        Assertions.assertEquals(List.of("whenDone"), calls, "the completion task of the caller must not be replaced");
    }

    @Test
    public void operationRunningOnAPlotBeforeIsStillCountedAfterTheQueueFinishes() {
        Plot plot = plot();
        plot.setMeta("running", 1);
        QueueCoordinator queue = queue();
        Mockito.when(queue.enqueue()).thenReturn(true);
        PlotModificationManager.enqueueWhileRunning(List.of(plot), queue);
        Assertions.assertEquals(2, plot.getRunning(), "the queue must count in addition to the operation running before");
        queue.getCompleteTask().run();
        Assertions.assertEquals(1, plot.getRunning(), "finishing the queue must only release its own mark");
    }

    @Test
    public void plotsOfAQueueThatRefusesToStartAreReleased() {
        Plot first = plot();
        Plot second = plot();
        QueueCoordinator queue = queue();
        Mockito.when(queue.enqueue()).thenReturn(false);
        boolean enqueued = PlotModificationManager.enqueueWhileRunning(List.of(first, second), queue);
        Assertions.assertFalse(enqueued, "a queue that did not start must be reported as not enqueued");
        Assertions.assertEquals(
                List.of(0, 0),
                List.of(first.getRunning(), second.getRunning()),
                "plots must not stay running when the queue did not start"
        );
    }

    @Test
    public void plotsOfAQueueThatFailsToStartAreReleased() {
        Plot first = plot();
        Plot second = plot();
        QueueCoordinator queue = queue();
        Mockito.when(queue.enqueue()).thenThrow(new IllegalStateException("queue failed to start"));
        Assertions.assertThrows(
                IllegalStateException.class,
                () -> PlotModificationManager.enqueueWhileRunning(List.of(first, second), queue),
                "the failure must stay visible"
        );
        Assertions.assertEquals(
                List.of(0, 0),
                List.of(first.getRunning(), second.getRunning()),
                "plots must not stay running when starting the queue throws"
        );
    }

    @Test
    public void idlePlotIsMergedWithItsIdleNeighbour() {
        MergeFixture fixture = new MergeFixture();
        Assertions.assertTrue(fixture.mergeNorth(), "two idle plots of the same owner must merge as before");
    }

    @Test
    public void mergeIsRefusedWhileAnOperationIsRunningOnThePlot() {
        MergeFixture fixture = new MergeFixture();
        fixture.plot.setMeta("running", 1);
        Assertions.assertFalse(
                fixture.mergeNorth(),
                "a plot whose roads are still being replaced must not be merged again, as the new base plot would be idle"
        );
        Mockito.verify(fixture.plot, Mockito.never()).mergePlot(Mockito.any(), Mockito.anyBoolean(), Mockito.any());
    }

    @Test
    public void mergeIsRefusedWhileAnOperationIsRunningOnTheNeighbour() {
        MergeFixture fixture = new MergeFixture();
        fixture.north.setMeta("running", 1);
        Assertions.assertFalse(
                fixture.mergeNorth(),
                "an idle plot must not be merged with a neighbour whose roads are still being replaced"
        );
        Mockito.verify(fixture.plot, Mockito.never()).mergePlot(Mockito.any(), Mockito.anyBoolean(), Mockito.any());
    }

    @Test
    public void editOnRunningPlotIsBlocked() {
        Assertions.assertTrue(
                PlotModificationManager.isEditBlocked(1, new FakePermissionHolder(), Permission.PERMISSION_ADMIN_DESTROY_OTHER),
                "breaking a block on a plot with a running operation must be refused"
        );
    }

    @Test
    public void editOnPlotWithSeveralRunningOperationsIsBlocked() {
        Assertions.assertTrue(
                PlotModificationManager.isEditBlocked(3, new FakePermissionHolder(), Permission.PERMISSION_ADMIN_BUILD_OTHER),
                "placing a block on a plot with several running operations must be refused"
        );
    }

    @Test
    public void editOnIdlePlotIsNotBlocked() {
        Assertions.assertFalse(
                PlotModificationManager.isEditBlocked(0, new FakePermissionHolder(), Permission.PERMISSION_ADMIN_DESTROY_OTHER),
                "a plot without a running operation must be editable as before"
        );
    }

    @Test
    public void editOnRunningPlotIsAllowedWithBypassPermission() {
        Assertions.assertFalse(
                PlotModificationManager.isEditBlocked(
                        1,
                        new FakePermissionHolder(Permission.PERMISSION_ADMIN_DESTROY_OTHER.toString()),
                        Permission.PERMISSION_ADMIN_DESTROY_OTHER
                ),
                "a player with the bypass permission must be able to edit a running plot"
        );
    }

    @Test
    public void bypassPermissionForBuildingDoesNotAllowBreaking() {
        Assertions.assertTrue(
                PlotModificationManager.isEditBlocked(
                        1,
                        new FakePermissionHolder(Permission.PERMISSION_ADMIN_BUILD_OTHER.toString()),
                        Permission.PERMISSION_ADMIN_DESTROY_OTHER
                ),
                "the bypass permission for building must not allow breaking on a running plot"
        );
    }

    @Test
    public void explosionOrPistonOnRunningPlotIsBlocked() {
        Assertions.assertTrue(
                PlotModificationManager.isEditBlocked(1),
                "an explosion or a piston must not change blocks on a plot with a running operation"
        );
    }

    @Test
    public void explosionOrPistonOnPlotWithSeveralRunningOperationsIsBlocked() {
        Assertions.assertTrue(
                PlotModificationManager.isEditBlocked(2),
                "an explosion or a piston must not change blocks on a plot with several running operations"
        );
    }

    @Test
    public void explosionOrPistonOnIdlePlotIsNotBlocked() {
        Assertions.assertFalse(
                PlotModificationManager.isEditBlocked(0),
                "explosions and pistons must work as before on a plot without a running operation"
        );
    }

    /**
     * A plot that only keeps its metadata, which is where the number of running operations is stored.
     */
    private static Plot plot() {
        Plot plot = Mockito.mock(Plot.class);
        Mockito.doCallRealMethod().when(plot).setMeta(Mockito.anyString(), Mockito.any());
        Mockito.doCallRealMethod().when(plot).deleteMeta(Mockito.anyString());
        Mockito.when(plot.getMeta(Mockito.anyString())).thenCallRealMethod();
        Mockito.when(plot.getRunning()).thenCallRealMethod();
        return plot;
    }

    /**
     * A queue that only keeps its completion task. The test decides whether it starts and when it finishes.
     */
    private static QueueCoordinator queue() {
        QueueCoordinator queue = Mockito.mock(QueueCoordinator.class);
        AtomicReference<Runnable> completeTask = new AtomicReference<>();
        Mockito.doAnswer(invocation -> {
            completeTask.set(invocation.getArgument(0));
            return null;
        }).when(queue).setCompleteTask(Mockito.any());
        Mockito.when(queue.getCompleteTask()).thenAnswer(invocation -> completeTask.get());
        return queue;
    }

    /**
     * A plot and its unmerged northern neighbour, both of the same owner.
     */
    private static final class MergeFixture {

        private final UUID owner = new UUID(0L, 1L);
        private final Plot plot = plot();
        private final Plot north = plot();

        private MergeFixture() {
            PlotArea area = Mockito.mock(PlotArea.class);
            QueueCoordinator queue = queue();
            Mockito.when(area.getQueue()).thenReturn(queue);
            for (Plot current : List.of(this.plot, this.north)) {
                Mockito.when(current.hasOwner()).thenReturn(true);
                Mockito.when(current.isOwner(this.owner)).thenReturn(true);
                Mockito.when(current.getArea()).thenReturn(area);
                Mockito.when(current.getManager()).thenReturn(Mockito.mock(PlotManager.class));
                Mockito.when(current.getBasePlot(false)).thenReturn(current);
                Mockito.when(current.getConnectedPlots()).thenReturn(Set.of(current));
            }
            Mockito.when(this.plot.getRelative(Direction.NORTH)).thenReturn(this.north);
        }

        private boolean mergeNorth() {
            PlotPlatform<?> platform = Mockito.mock(PlotPlatform.class);
            Mockito.when(platform.injector()).thenReturn(Mockito.mock(Injector.class));
            final PlotModificationManager manager;
            // the manager looks its collaborators up on the platform when it is created
            try (MockedStatic<PlotSquared> plotSquared = Mockito.mockStatic(PlotSquared.class)) {
                plotSquared.when(PlotSquared::platform).thenReturn(platform);
                manager = new PlotModificationManager(this.plot);
            }
            return manager.autoMerge(Direction.NORTH, 8, this.owner, null, true);
        }

    }

    /**
     * Stands in for the plots of a merge and its queue. A plot is an operation counter here, as on the real plot.
     */
    private static final class FakeMerge {

        private final List<AtomicInteger> plots = new ArrayList<>();
        private @Nullable Runnable existingCompleteTask;
        private Runnable release;
        private Runnable completeTask;

        private FakeMerge(final int plotCount) {
            for (int i = 0; i < plotCount; i++) {
                this.plots.add(new AtomicInteger());
            }
        }

        private void mark() {
            this.release = PlotModificationManager.markUntilReleased(
                    this.plots,
                    AtomicInteger::incrementAndGet,
                    AtomicInteger::decrementAndGet
            );
        }

        private boolean enqueue(final boolean queueStarts) {
            mark();
            this.completeTask = PlotModificationManager.chainCompleteTask(this.existingCompleteTask, this.release);
            return PlotModificationManager.enqueueOrRelease(() -> queueStarts, this.release);
        }

        private void finishQueue() {
            this.completeTask.run();
        }

        private List<Integer> running() {
            return this.plots.stream().map(AtomicInteger::get).toList();
        }

    }

    private static final class FakePermissionHolder implements PermissionHolder {

        private final Set<String> permissions;

        private FakePermissionHolder(final String... permissions) {
            this.permissions = Set.of(permissions);
        }

        @Override
        public boolean hasPermission(final @NonNull String permission, final boolean notify) {
            return this.permissions.contains(permission);
        }

        @Override
        public boolean hasPermission(
                final @Nullable String world,
                final @NonNull String permission
        ) {
            return this.permissions.contains(permission);
        }

        @Override
        public boolean hasKeyedPermission(
                final @Nullable String world,
                final @NonNull String permission,
                final @NonNull String key
        ) {
            return false;
        }

    }

}
