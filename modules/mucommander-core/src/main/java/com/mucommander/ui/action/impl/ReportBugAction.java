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

package com.mucommander.ui.action.impl;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import com.mucommander.Activator;
import com.mucommander.RuntimeConstants;
import com.mucommander.desktop.ActionType;
import com.mucommander.ui.action.AbstractActionDescriptor;
import com.mucommander.ui.action.ActionCategory;
import com.mucommander.ui.main.MainFrame;

/**
 * Opens the AmberCommander bug report form with basic system information.
 *
 * @author Maxence Bernard
 */
public class ReportBugAction extends OpenURLInBrowserAction {

    public ReportBugAction(MainFrame mainFrame, Map<String,Object> properties) {
        super(mainFrame, properties);
        var version = RuntimeConstants.VERSION + (Activator.portable ? " (portable)" : "");
        var commit = RuntimeConstants.GIT_HASH;
        if (!commit.isBlank() && !"?".equals(commit)) {
            version += " (build " + commit.substring(0, Math.min(7, commit.length())) + ")";
        }
        var javaVersion = System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")";
        var osVersion = System.getProperty("os.name") + " " + System.getProperty("os.version")
                + " (" + System.getProperty("os.arch") + ")";
        putValue(URL_PROPERTY_KEY, RuntimeConstants.REPORT_BUG_URL + "?template=bug_report.yml"
                + "&version=" + URLEncoder.encode(version, StandardCharsets.UTF_8)
                + "&java-version=" + URLEncoder.encode(javaVersion, StandardCharsets.UTF_8)
                + "&os-version=" + URLEncoder.encode(osVersion, StandardCharsets.UTF_8));
    }

    public static class Descriptor extends AbstractActionDescriptor {
        public String getId() { return ActionType.ReportBug.getId(); }

        public ActionCategory getCategory() { return ActionCategory.MISC; }
    }
}
