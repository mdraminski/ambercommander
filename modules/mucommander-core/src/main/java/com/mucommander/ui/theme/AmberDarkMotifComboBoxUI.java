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

package com.mucommander.ui.theme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.UIManager;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicComboBoxUI;

/** Gives the Motif combo box arrow a border independent of its glyph color. */
public final class AmberDarkMotifComboBoxUI extends BasicComboBoxUI {
    public static ComponentUI createUI(JComponent component) {
        return new AmberDarkMotifComboBoxUI();
    }

    @Override
    protected JButton createArrowButton() {
        JButton button = super.createArrowButton();
        // An explicit border prevents BasicArrowButton from using the bright glyph color in its bevel.
        button.setBorder(BorderFactory.createLineBorder(UIManager.getColor("ComboBox.arrowButtonBorder")));
        return button;
    }
}
