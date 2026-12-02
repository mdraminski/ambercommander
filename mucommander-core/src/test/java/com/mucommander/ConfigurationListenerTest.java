/**
 * This file is part of muCommander, http://www.mucommander.com
 *
 * muCommander is free software; you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * muCommander is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.mucommander;

import com.mucommander.commons.conf.Configuration;
import com.mucommander.commons.conf.ConfigurationListener;
import org.testng.annotations.Test;

import java.lang.ref.Reference;
import java.util.concurrent.atomic.AtomicInteger;

import static org.testng.Assert.assertEquals;

public class ConfigurationListenerTest {

    @Test
    public void testListenersCanChangeDuringNotification() {
        var conf = new Configuration();
        var notified = new AtomicInteger();
        var registeredLater = new AtomicInteger();
        ConfigurationListener replacement = event -> registeredLater.incrementAndGet();
        ConfigurationListener[] initial = new ConfigurationListener[2];
        initial[0] = event -> {
            notified.incrementAndGet();
            conf.removeConfigurationListener(initial[0]);
            conf.addConfigurationListener(replacement);
        };
        initial[1] = event -> {
            notified.incrementAndGet();
            conf.removeConfigurationListener(initial[1]);
            conf.addConfigurationListener(replacement);
        };
        conf.addConfigurationListener(initial[0]);
        conf.addConfigurationListener(initial[1]);

        assertEquals(conf.getVariable("variable", "value"), "value");
        assertEquals(notified.get(), 2);
        assertEquals(registeredLater.get(), 0);

        conf.setVariable("variable", "updated");
        assertEquals(notified.get(), 2);
        assertEquals(registeredLater.get(), 1);
        Reference.reachabilityFence(replacement);
    }
}
