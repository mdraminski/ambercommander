/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */

package com.mucommander.viewer;

import javax.swing.JTextArea;

/** An optional capability of the text viewer service for bounded, read-only previews. */
public interface TextPreviewRenderer {
    Preview createTextPreview();

    interface Preview {
        JTextArea getTextArea();

        void setFileName(String fileName);

        void applySyntaxTheme();
    }
}
