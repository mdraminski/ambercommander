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

package com.mucommander.ui.action.impl;

import java.awt.Dialog;
import java.awt.KeyboardFocusManager;
import java.util.Map;

import com.mucommander.desktop.ActionType;
import com.mucommander.ui.action.AbstractActionDescriptor;
import com.mucommander.ui.action.ActionCategory;
import com.mucommander.ui.action.ActionDescriptor;
import com.mucommander.ui.action.MuAction;
import com.mucommander.ui.dialog.about.UserGuideDialog;
import com.mucommander.ui.main.MainFrame;

/** Opens the User Guide bundled with AmberCommander, optionally at a section. */
public class GoToDocumentationAction extends MuAction {
    public static final String TOPIC_PROPERTY_KEY = "topic";

    public GoToDocumentationAction(MainFrame mainFrame, Map<String, Object> properties) {
        super(mainFrame, properties);
        setIcon(getStandardIcon());
    }

    @Override
    public void performAction() {
        var activeWindow = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
        UserGuideDialog.open(activeWindow instanceof Dialog ? activeWindow : mainFrame.getJFrame(),
                (String) getValue(TOPIC_PROPERTY_KEY));
    }

    @Override
    public ActionDescriptor getDescriptor() {
        return new Descriptor();
    }

    public static class Descriptor extends AbstractActionDescriptor {
        @Override
        public String getId() { return ActionType.GoToDocumentation.getId(); }

        @Override
        public ActionCategory getCategory() { return ActionCategory.MISC; }
    }
}
