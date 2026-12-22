/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.viewer.text;

import javax.swing.JTextArea;

import com.mucommander.ui.theme.ThemeManager;
import com.mucommander.viewer.TextPreviewRenderer;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

final class SyntaxTextPreview implements TextPreviewRenderer.Preview {
    private final RSyntaxTextArea textArea = new RSyntaxTextArea();
    private final Runnable restoreDefaults = TextSyntaxPalette.captureDefaults(textArea);
    private TextSyntaxPalette palette;

    SyntaxTextPreview() {
        textArea.setEditable(false);
        textArea.setHighlightCurrentLine(false);
        textArea.setBracketMatchingEnabled(false);
        textArea.setMarkOccurrences(false);
        textArea.setHyperlinksEnabled(false);
    }

    @Override
    public JTextArea getTextArea() {
        return textArea;
    }

    @Override
    public void setFileName(String fileName) {
        textArea.setSyntaxEditingStyle(TextEditorImpl.syntaxStyleFor(fileName));
    }

    @Override
    public void applySyntaxTheme() {
        TextSyntaxPalette current = TextSyntaxPalette.forAppearance(ThemeManager.getCurrentTheme().getAppearance());
        if (palette != current) {
            if (current == null) {
                restoreDefaults.run();
            } else {
                current.apply(textArea);
            }
            palette = current;
        }
    }
}
