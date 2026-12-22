/*
 * Modified for AmberCommander in 2026.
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

package com.mucommander.core;

import java.net.MalformedURLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mucommander.commons.conf.Configuration;
import com.mucommander.commons.file.FileURL;
import com.mucommander.snapshot.MuSnapshot;
import com.mucommander.ui.event.LocationEvent;
import com.mucommander.ui.event.LocationListener;
import com.mucommander.ui.main.FolderPanel;
import com.mucommander.ui.main.MainFrame;

/**
 * This class tracks location changing events, in every {@link FolderPanel} or {@link MainFrame},
 * and saves those locations, thus creating a global location history tracking.
 * 
 * <p>FolderHistory also keeps track of the last visited location so that it can be saved and recalled the next time the
 * application is started.</p>
 * 
 * @author Arik Hadas
 */
public class GlobalLocationHistory implements LocationListener {
	private static final Logger LOGGER = LoggerFactory.getLogger(GlobalLocationHistory.class);
	
	/** Locations that were accessed */
	private final Set<FileURL> history = new LinkedHashSet<>();
	
	/** Maximum number of location that would be saved */
	private static final int MAX_CAPACITY = 100;
	
	private static class SharedHistory {
		private static final GlobalLocationHistory INSTANCE = new GlobalLocationHistory(MuSnapshot.getSnapshot());
	}

	GlobalLocationHistory(Configuration snapshot) {
		// Restore the global history from last run
		int nbLocations = snapshot.getIntegerVariable(MuSnapshot.getRecentLocationsCountVariable());
    	for (int i=0; i<nbLocations; ++i) {
            String filePath = snapshot.getVariable(MuSnapshot.getRecentLocationVariable(i));
            if (filePath == null) {
                LOGGER.error("failed to restore recent location with index {}", i);
                continue;
            }

			try {
				remember(FileURL.getFileURL(filePath));
			} catch (MalformedURLException e) {
				LOGGER.debug("Got invalid URL from the snapshot file: " + filePath, e);
			}
    	}
	}

	/**
	 * Returns Singleton instance of this class
	 * 
	 * @return Singleton instance of this class
	 */
	public static final GlobalLocationHistory Instance() {
		return SharedHistory.INSTANCE;
	}

	/**
	 * Returns a snapshot of the tracked locations from least to most recently accessed.
	 * 
	 * @return all the tracked locations
	 */
	public synchronized List<FileURL> getHistory() {
		return new ArrayList<>(history);
	}
	
	/**
	 * Checks if the given file presents in the global history.
	 *
	 * @param folderURL the URL to check
	 * @return true if a file that matches the given URL exists in the global history, false otherwise.
	 */
	public synchronized boolean contains(FileURL folderURL) {
		return history.contains(folderURL);
	}
	
	///////////////////////
	/// LocationAdapter ///
	///////////////////////
	
	public void locationChanged(LocationEvent locationEvent) {
		remember(locationEvent.getFolderURL());
	}

	private synchronized void remember(FileURL location) {
		if (location == null)
			return;

		// Move revisited locations to the end and evict the oldest entry when full.
		history.remove(location);
		if (history.size() == MAX_CAPACITY)
			history.remove(history.iterator().next());
		history.add(location);
	}
}
