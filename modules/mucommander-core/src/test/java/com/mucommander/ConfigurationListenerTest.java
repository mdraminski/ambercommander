/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: LGPL-3.0-or-later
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
