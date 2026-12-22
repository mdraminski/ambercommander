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

package com.mucommander.desktop.macos;

import java.io.File;
import java.util.List;

import org.testng.annotations.Test;

import com.mucommander.desktop.macos.MacOpenWith.Application;

import static org.testng.Assert.assertEquals;

public class MacOpenWithTest {
    @Test
    public void defaultWinsAcrossDuplicateInstallations() {
        var old = new Application(new File("/Volumes/A/Z.app"), "Z", "org.example.z", false);
        var current = new Application(new File("/Applications/Z.app"), "Z", "org.example.z", true);
        var b = new Application(new File("/Applications/B.app"), "B", null, false);
        var a = new Application(new File("/Applications/A.app"), "A", null, false);
        assertEquals(MacOpenWith.ordered(List.of(b, old, a, current, old, b)), List.of(current, a, b));
    }

    @Test
    public void noRegisteredApplicationIsValid() {
        assertEquals(MacOpenWith.ordered(List.of()), List.of());
    }
}
