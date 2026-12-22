/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.desktop;

import java.util.LinkedHashMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

import javax.swing.Icon;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Session-wide LRU of application icons. Associations and document actions are never stored. */
public final class OpenWithIconCache {
    private static final Logger LOGGER = LoggerFactory.getLogger(OpenWithIconCache.class);
    public static final OpenWithIconCache SHARED = new OpenWithIconCache(256);

    private final int limit;
    private final LinkedHashMap<String, FutureTask<Icon>> icons = new LinkedHashMap<>(16, 0.75f, true);

    OpenWithIconCache(int limit) {
        this.limit = limit;
    }

    /** Called on a lookup worker. Concurrent lookups of the same icon share one load. */
    public Icon get(String key, Callable<Icon> loader) {
        if (key == null || key.isBlank())
            return null;

        FutureTask<Icon> task;
        synchronized (icons) {
            task = icons.computeIfAbsent(key, unused -> new FutureTask<>(loader));
            if (icons.size() > limit)
                icons.remove(icons.keySet().iterator().next());
        }
        // Native icon loading must not hold the map lock. FutureTask runs the loader only once.
        task.run();
        try {
            Icon icon = task.get();
            if (icon != null)
                return icon;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (ExecutionException e) {
            LOGGER.debug("Could not load Open With icon for {}", key, e.getCause());
        }
        // Missing or failed icons may become available on the next lookup.
        synchronized (icons) {
            icons.remove(key, task);
        }
        return null;
    }
}
