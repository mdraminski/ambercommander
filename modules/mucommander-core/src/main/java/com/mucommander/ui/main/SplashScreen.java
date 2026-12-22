/*
 * Modified for AmberCommander in 2026. Original author: Maxence Bernard.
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

package com.mucommander.ui.main;

import com.mucommander.RuntimeConstants;
import com.mucommander.commons.file.util.ResourceLoader;
import com.mucommander.commons.util.ui.dialog.DialogToolkit;

import javax.swing.ImageIcon;
import javax.swing.JPanel;
import javax.swing.JWindow;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/** Startup branding rendered at the display's native scale, including Retina displays. */
public class SplashScreen extends JWindow {
    private final SplashPanel splash;

    public SplashScreen(String version, String loadingMessage) {
        splash = new SplashPanel(version, loadingMessage);
        setContentPane(splash);
        pack();
        DialogToolkit.centerOnScreen(this);
        setVisible(true);
    }

    public void setLoadingMessage(String message) {
        splash.loadingMessage = message;
        splash.repaint();
    }

    static final class SplashPanel extends JPanel {
        private final String version;
        private volatile String loadingMessage;
        // Do not initialise IconManager: startup configuration may not have been loaded yet.
        private final ImageIcon logo = new ImageIcon(ResourceLoader.getResourceAsURL(
                "/images/mucommander/icon512_24.png"));

        SplashPanel(String version, String loadingMessage) {
            this.version = version;
            this.loadingMessage = loadingMessage;
            setPreferredSize(new Dimension(620, 280));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setPaint(new GradientPaint(0, 0, new Color(46, 32, 22),
                        getWidth(), getHeight(), new Color(24, 23, 24)));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.drawImage(logo.getImage(), 32, 39, 176, 176, this);
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30));
                g.setColor(new Color(255, 190, 65));
                g.drawString(RuntimeConstants.APP_NAME, 232, 112);
                g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
                g.setColor(new Color(241, 228, 209));
                g.drawString("Version " + version, 234, 143);
                g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
                g.setColor(new Color(187, 172, 151));
                g.drawString("By " + RuntimeConstants.APP_AUTHOR, 234, 171);
                g.drawString("Based on muCommander", 234, 193);
                g.setColor(new Color(86, 65, 40));
                g.drawLine(28, 228, getWidth() - 28, 228);
                g.setColor(new Color(234, 213, 180));
                g.drawString(loadingMessage == null ? "" : loadingMessage, 30, 255);
            } finally {
                g.dispose();
            }
        }
    }
}
