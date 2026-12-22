/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.desktop;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.ImageIcon;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OpenWithIconCacheTest {
    @Test
    void accessRefreshesRecencyAndEvictsLeastRecentlyUsed() {
        var cache = new OpenWithIconCache(2);
        var first = cache.get("one", ImageIcon::new);
        var second = cache.get("two", ImageIcon::new);
        assertSame(first, cache.get("one", ImageIcon::new));
        cache.get("three", ImageIcon::new);
        assertSame(first, cache.get("one", ImageIcon::new));
        assertNotSame(second, cache.get("two", ImageIcon::new));
    }

    @Test
    void missingAndFailedIconsAreRetried() {
        var cache = new OpenWithIconCache(2);
        assertNull(cache.get("app", () -> null));
        assertNull(cache.get("app", () -> { throw new IOException(); }));
        assertNotNull(cache.get("app", ImageIcon::new));
    }

    @Test
    void simultaneousLookupsShareOneLoadWithoutBlockingOtherKeys() throws Exception {
        var cache = new OpenWithIconCache(2);
        var workers = Executors.newFixedThreadPool(3);
        var started = new CountDownLatch(1);
        var finish = new CountDownLatch(1);
        var loads = new AtomicInteger();
        try {
            var first = workers.submit(() -> cache.get("app", () -> {
                loads.incrementAndGet();
                started.countDown();
                finish.await();
                return new ImageIcon();
            }));
            assertTrue(started.await(5, TimeUnit.SECONDS));
            var second = workers.submit(() -> cache.get("app", () -> {
                loads.incrementAndGet();
                return new ImageIcon();
            }));
            assertNotNull(workers.submit(() -> cache.get("another", ImageIcon::new)).get(5, TimeUnit.SECONDS));
            finish.countDown();
            assertSame(first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS));
            assertEquals(1, loads.get());
        } finally {
            finish.countDown();
            workers.shutdownNow();
        }
    }
}
