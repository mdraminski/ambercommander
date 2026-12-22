/*
 * Modified for AmberCommander in 2026. Original author: Maxence Bernard.
 *
 * This file is part of muCommander, http://www.mucommander.com
 *
 * muCommander is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * muCommander is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.mucommander.desktop;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mucommander.commons.file.AbstractFile;

/**
 * Moves files to the trash asynchronously. Requests are grouped until the queue is idle for one second
 * or a caller requests an immediate flush with {@link #waitForPendingOperations()}.
 */
public abstract class QueuedTrash extends AbstractTrash {
    private static final Logger LOGGER = LoggerFactory.getLogger(QueuedTrash.class);
    private static final long QUEUE_PERIOD = TimeUnit.SECONDS.toNanos(1);

    private final Object queueLock = new Object();
    private final List<AbstractFile> queuedFiles = new ArrayList<>();
    private Thread worker;
    private Runnable onBatchError;
    private long batchDeadline;
    private boolean flushRequested;

    /** Moves one batch and returns whether all its files could be moved. */
    protected abstract boolean moveToTrash(List<AbstractFile> queuedFiles);

    @Override
    public boolean moveToTrash(AbstractFile file, Runnable showErrorDialog) {
        if (!canMoveToTrash(file)) {
            return false;
        }
        synchronized (queueLock) {
            if (queuedFiles.isEmpty()) {
                onBatchError = showErrorDialog;
            }
            queuedFiles.add(file);
            batchDeadline = System.nanoTime() + QUEUE_PERIOD;

            if (worker == null) {
                worker = new Thread(this::processBatches, "Move to Trash");
                worker.start();
            }
        }
        return true;
    }

    @Override
    public void waitForPendingOperations() {
        boolean interrupted = false;
        synchronized (queueLock) {
            Thread pendingWorker = worker;
            if (pendingWorker == null) {
                return;
            }
            flushRequested = true;
            queueLock.notifyAll();
            while (worker == pendingWorker) {
                try {
                    queueLock.wait();
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void processBatches() {
        while (true) {
            List<AbstractFile> batch;
            Runnable onError;
            synchronized (queueLock) {
                if (queuedFiles.isEmpty()) {
                    worker = null;
                    flushRequested = false;
                    queueLock.notifyAll();
                    return;
                }
                for (long remaining = batchDeadline - System.nanoTime();
                        !flushRequested && remaining > 0;
                        remaining = batchDeadline - System.nanoTime()) {
                    try {
                        TimeUnit.NANOSECONDS.timedWait(queueLock, remaining);
                    } catch (InterruptedException e) {
                        flushRequested = true;
                    }
                }
                batch = new ArrayList<>(queuedFiles);
                queuedFiles.clear();
                onError = onBatchError;
                onBatchError = null;
            }

            boolean moved = false;
            try {
                moved = moveToTrash(batch);
            } catch (RuntimeException e) {
                LOGGER.warn("Could not move files to the trash", e);
            }
            if (!moved && onError != null) {
                try {
                    onError.run();
                } catch (RuntimeException e) {
                    LOGGER.warn("Could not report a trash operation failure", e);
                }
            }
        }
    }
}
