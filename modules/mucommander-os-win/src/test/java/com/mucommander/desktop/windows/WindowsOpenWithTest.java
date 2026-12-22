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

package com.mucommander.desktop.windows;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class WindowsOpenWithTest {
    @Test
    void useOnlyLastExtension() {
        assertEquals(".txt", WindowsOpenWith.extension(new File("Katalog.1/Zażółć x.txt")));
        assertEquals("", WindowsOpenWith.extension(new File("folder.1/README")));
        assertEquals("", WindowsOpenWith.extension(new File("name.")));
    }

    @Test
    void defaultBeforeAlphabeticalAlternatives() {
        var names = Map.of("a.exe", "Alpha", "b.exe", "Beta", "z.exe", "Zeta");
        var apps = WindowsOpenWith.ordered(new File("a.txt"), names, "Z.EXE", "Alpha");
        assertTrue(apps.get(0).isDefault);
        assertEquals("Zeta", apps.get(0).name);
        assertEquals("Alpha", apps.get(1).name);
        assertEquals("Beta", apps.get(2).name);
        assertEquals(1, apps.stream().filter(a -> a.isDefault).count());
        assertEquals("Beta", WindowsOpenWith.ordered(new File("b.txt"), names, "", "Beta").get(0).name);
        assertTrue(WindowsOpenWith.ordered(new File("b.txt"), names, "", "").stream().noneMatch(a -> a.isDefault));
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void shellEnumeratesTextHandlers(@TempDir Path temp) throws Exception {
        File text = Files.writeString(temp.resolve("Zażółć 1.txt"), "test").toFile();
        var apps = WindowsOpenWith.applications(text);
        assertFalse(apps.isEmpty());
        assertTrue(apps.stream().noneMatch(app -> app.name.isBlank()));
        assertTrue(apps.stream().skip(1).noneMatch(app -> app.isDefault));
    }
}
