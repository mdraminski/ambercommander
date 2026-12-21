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


package com.mucommander.ui.icon;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.awt.image.MultiResolutionImage;

import javax.swing.Icon;
import javax.swing.JLabel;

import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

public class SvgIconTest {
    @Test
    public void preservesVectorPaintingWhenScaledAndPadded() {
        var icon = IconManager.getInterfaceIcon(IconManager.ACTION_ICON_SET, "GoBack.png");
        var padded = IconManager.getPaddedIcon(IconManager.getScaledIcon(icon, 1.25f), new Insets(3, 4, 3, 4));
        assertTrue(IconManager.isVectorIcon(padded));
        assertEquals(padded.getIconWidth(), 28);
        assertEquals(padded.getIconHeight(), 26);
        assertTrue(padded.getImage() instanceof MultiResolutionImage);

        var label = new JLabel();
        label.setForeground(Color.WHITE);
        BufferedImage normal = render(padded, label, 1);
        BufferedImage retina = render(padded, label, 2);

        assertEquals(retina.getRGB(0, 0), 0);
        assertTrue(containsColor(retina, Color.WHITE));
        assertTrue(hasSubpixelDetail(normal, retina), "Retina drawing should differ from enlarged 1x pixels");
    }

    @Test
    public void switchesAnExistingIconBetweenItsTwoVectorDrawings() {
        var folder = IconManager.getInterfaceIcon(IconManager.FILE_ICON_SET, "folder.png");
        var label = new JLabel();
        label.setForeground(Color.WHITE);
        boolean previousStyle = IconManager.isColorfulIcons();
        try {
            IconManager.setColorfulIcons(false);
            var flat = render(folder, label, 2);
            assertTrue(containsColor(flat, Color.WHITE));

            IconManager.setColorfulIcons(true);
            var color = render(folder, label, 2);
            assertEquals(color.getWidth(), 32);
            assertEquals(color.getHeight(), 32);
            assertEquals(color.getRGB(0, 0), 0);
            assertTrue(containsColor(color, new Color(0xFFD477)), "The front of the folder is amber");
            assertTrue(containsColor(color, new Color(0xD89327)), "The rear of the folder is darker amber");
        } finally {
            IconManager.setColorfulIcons(previousStyle);
        }
    }

    private static BufferedImage render(Icon icon, JLabel label, int scale) {
        var image = new BufferedImage(icon.getIconWidth() * scale, icon.getIconHeight() * scale,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.scale(scale, scale);
            icon.paintIcon(label, graphics, 0, 0);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static boolean containsColor(BufferedImage image, Color color) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (image.getRGB(x, y) == color.getRGB()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasSubpixelDetail(BufferedImage normal, BufferedImage retina) {
        for (int y = 0; y < retina.getHeight(); y++) {
            for (int x = 0; x < retina.getWidth(); x++) {
                if (retina.getRGB(x, y) != normal.getRGB(x / 2, y / 2)) {
                    return true;
                }
            }
        }
        return false;
    }
}
