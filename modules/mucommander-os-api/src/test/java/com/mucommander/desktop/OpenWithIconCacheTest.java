/*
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
