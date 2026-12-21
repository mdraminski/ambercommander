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

package com.mucommander.core;

import com.mucommander.commons.conf.Configuration;
import com.mucommander.commons.file.FileURL;
import com.mucommander.snapshot.MuSnapshot;
import com.mucommander.ui.event.LocationEvent;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class GlobalLocationHistoryTest {
    @Test
    public void restoresHistoryAndMovesRevisitedLocationsToTheEnd() throws Exception {
        FileURL first = FileURL.getFileURL("file:///history/first");
        FileURL second = FileURL.getFileURL("file:///history/second");
        var snapshot = new Configuration();
        snapshot.setVariable(MuSnapshot.getRecentLocationsCountVariable(), 2);
        snapshot.setVariable(MuSnapshot.getRecentLocationVariable(0), first.toString());
        snapshot.setVariable(MuSnapshot.getRecentLocationVariable(1), second.toString());
        var history = new GlobalLocationHistory(snapshot);

        List<FileURL> before = history.getHistory();
        history.locationChanged(new LocationEvent(first));
        history.locationChanged(new LocationEvent(null));

        assertEquals(before, List.of(first, second));
        assertEquals(history.getHistory(), List.of(second, first));
        assertTrue(history.contains(first));
        assertFalse(history.contains(null));
    }

    @Test
    public void takesConsistentSnapshotsWhileBothPanelsAddLocations() throws Exception {
        var locations = new ArrayList<FileURL>();
        for (int i = 0; i < 160; i++) {
            locations.add(FileURL.getFileURL("file:///history/" + i));
        }
        var history = new GlobalLocationHistory(new Configuration());
        var started = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var left = workers.submit(() -> {
                started.await();
                recordVisits(history, locations.subList(0, 80));
                return null;
            });
            var right = workers.submit(() -> {
                started.await();
                recordVisits(history, locations.subList(80, 160));
                return null;
            });
            started.countDown();
            for (int i = 0; i < 1000; i++) {
                List<FileURL> copy = history.getHistory();
                assertTrue(copy.size() <= 100);
                assertFalse(copy.contains(null));
                assertEquals(new HashSet<>(copy).size(), copy.size());
            }
            left.get();
            right.get();
        }
        assertEquals(history.getHistory().size(), 100);
    }

    private static void recordVisits(GlobalLocationHistory history, List<FileURL> locations) {
        for (int i = 0; i < 1000; i++) {
            history.locationChanged(new LocationEvent(locations.get(i % locations.size())));
        }
    }
}
