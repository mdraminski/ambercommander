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

package com.mucommander.ui.main;

import com.mucommander.commons.conf.ConfigurationListener;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.conf.MuPreferences;
import com.mucommander.text.SizeFormat;
import com.mucommander.translator.Translator;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Graphics;
import java.awt.event.HierarchyEvent;
import java.lang.management.ManagementFactory;
import java.util.concurrent.CompletableFuture;

/** A compact readout of used and committed JVM heap memory. */
final class JvmHeapIndicator extends StatusBar.MeterLabel {
    private static final int REFRESH_INTERVAL_MS = 5_000;
    private static final int SIZE_FORMAT = SizeFormat.DIGITS_MEDIUM | SizeFormat.UNIT_SHORT | SizeFormat.INCLUDE_SPACE;
    private final Timer timer = new Timer(REFRESH_INTERVAL_MS, event -> updateUsage());
    // The configuration keeps a weak reference to its listeners.
    private final ConfigurationListener preferencesListener = event -> {
        if (MuPreferences.SHOW_JVM_HEAP.equals(event.getVariable())) {
            SwingUtilities.invokeLater(this::applyPreference);
        }
    };
    private double usage;
    private String heapDetails;
    private SystemMemory systemMemory;
    private boolean samplingSystemMemory;

    JvmHeapIndicator() {
        addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) {
                return;
            }
            if (isShowing()) {
                updateUsage();
                timer.start();
            } else {
                timer.stop();
            }
        });
        MuConfigurations.addPreferencesListener(preferencesListener);
        applyPreference();
    }

    private void applyPreference() {
        setVisible(MuConfigurations.getPreferences().getVariable(
                MuPreference.SHOW_JVM_HEAP, MuPreferences.DEFAULT_SHOW_JVM_HEAP));
    }

    private void updateUsage() {
        var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        long committed = heap.getCommitted();
        long used = heap.getUsed();
        usage = committed == 0 ? 0 : Math.min(1, (double) used / committed);
        String usedSize = SizeFormat.format(used, SIZE_FORMAT);
        String committedSize = SizeFormat.format(committed, SIZE_FORMAT);
        setText(Translator.get("status_bar.jvm_heap", usedSize, committedSize));
        String details = Translator.get("status_bar.jvm_heap_details", usedSize, committedSize, usage);
        long maximum = heap.getMax();
        if (maximum >= 0) {
            details += " · " + Translator.get("status_bar.jvm_heap_max", SizeFormat.format(maximum, SIZE_FORMAT));
        }
        heapDetails = details;
        updateTooltip();
        repaint();

        if (!samplingSystemMemory) {
            samplingSystemMemory = true;
            CompletableFuture.supplyAsync(SystemMemory::sample).thenAccept(memory -> SwingUtilities.invokeLater(() -> {
                samplingSystemMemory = false;
                systemMemory = memory;
                updateTooltip();
            }));
        }
    }

    private void updateTooltip() {
        String system = Translator.get("status_bar.system_memory_unavailable");
        if (systemMemory != null) {
            long used = systemMemory.total - systemMemory.available;
            system = Translator.get("status_bar.system_memory_details",
                    SizeFormat.format(used, SIZE_FORMAT), (double) used / systemMemory.total,
                    SizeFormat.format(systemMemory.available, SIZE_FORMAT), (double) systemMemory.available / systemMemory.total,
                    SizeFormat.format(systemMemory.total, SIZE_FORMAT));
        }
        setToolTipText("<html>" + heapDetails + "<br>" + system + "</html>");
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        paintUsageMeter(g, usage);
    }
}
