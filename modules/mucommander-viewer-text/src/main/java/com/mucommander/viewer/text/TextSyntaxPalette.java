/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.viewer.text;

import java.awt.Color;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;

import com.mucommander.ui.theme.ThemeAppearance;

import static org.fife.ui.rsyntaxtextarea.TokenTypes.*;

/** Syntax colors shared by the text viewer, editor, and Quick View. */
enum TextSyntaxPalette {
    LIGHT(0x15499e, 0x256238, 0x52616e, 0x663d99, 0x874009, 0x166363, 0xa02331,
            0xeff4fa, 0xfee4a4, 0xe4edf7),
    DARK(0x92c8ff, 0xa3d99b, 0xaebac7, 0xdcb6ff, 0xf5c47c, 0x83d6d0, 0xff9b99,
            0x2d353e, 0x57401f, 0x344653);

    private final Color keywords;
    private final Color strings;
    private final Color comments;
    private final Color literals;
    private final Color attributes;
    private final Color symbols;
    private final Color errors;
    private final Color currentLine;
    private final Color searchMatch;
    private final Color occurrences;

    TextSyntaxPalette(int keywords, int strings, int comments, int literals, int attributes,
                      int symbols, int errors, int currentLine, int searchMatch, int occurrences) {
        this.keywords = new Color(keywords);
        this.strings = new Color(strings);
        this.comments = new Color(comments);
        this.literals = new Color(literals);
        this.attributes = new Color(attributes);
        this.symbols = new Color(symbols);
        this.errors = new Color(errors);
        this.currentLine = new Color(currentLine);
        this.searchMatch = new Color(searchMatch);
        this.occurrences = new Color(occurrences);
    }

    static TextSyntaxPalette forAppearance(ThemeAppearance appearance) {
        switch (appearance) {
            case AMBER_LIGHT: return LIGHT;
            case AMBER_DARK: return DARK;
            default: return null;
        }
    }

    void apply(RSyntaxTextArea textArea) {
        SyntaxScheme scheme = textArea.getDefaultSyntaxScheme();
        // Keep the default font styles and let uncategorized tokens use the theme's text color.
        for (var style : scheme.getStyles()) {
            style.foreground = null;
            style.background = null;
        }
        setForeground(scheme, keywords, RESERVED_WORD, RESERVED_WORD_2, DATA_TYPE, MARKUP_TAG_NAME,
                PREPROCESSOR, MARKUP_DTD, MARKUP_PROCESSING_INSTRUCTION);
        setForeground(scheme, strings, LITERAL_STRING_DOUBLE_QUOTE, LITERAL_CHAR, LITERAL_BACKQUOTE,
                MARKUP_TAG_ATTRIBUTE_VALUE, MARKUP_CDATA, REGEX);
        setForeground(scheme, comments, COMMENT_EOL, COMMENT_MULTILINE, COMMENT_DOCUMENTATION,
                COMMENT_KEYWORD, COMMENT_MARKUP, MARKUP_COMMENT);
        setForeground(scheme, literals, LITERAL_BOOLEAN, LITERAL_NUMBER_DECIMAL_INT,
                LITERAL_NUMBER_FLOAT, LITERAL_NUMBER_HEXADECIMAL);
        setForeground(scheme, attributes, ANNOTATION, MARKUP_TAG_ATTRIBUTE);
        setForeground(scheme, symbols, FUNCTION, VARIABLE, MARKUP_ENTITY_REFERENCE,
                MARKUP_TAG_DELIMITER, MARKUP_CDATA_DELIMITER);
        setForeground(scheme, errors, ERROR_IDENTIFIER, ERROR_NUMBER_FORMAT, ERROR_STRING_DOUBLE, ERROR_CHAR);

        textArea.setSyntaxScheme(scheme);
        textArea.setCurrentLineHighlightColor(currentLine);
        textArea.setMarkAllHighlightColor(searchMatch);
        textArea.setMarkOccurrencesColor(occurrences);
        textArea.setMatchedBracketBGColor(occurrences);
        textArea.setMatchedBracketBorderColor(comments);
        textArea.setHyperlinkForeground(keywords);
        // Embedded languages such as PHP use the same background as the enclosing document.
        textArea.setHighlightSecondaryLanguages(false);
        textArea.setUseSelectedTextColor(true);
    }

    static Runnable captureDefaults(RSyntaxTextArea textArea) {
        Color currentLine = textArea.getCurrentLineHighlightColor();
        Color searchMatch = textArea.getMarkAllHighlightColor();
        Color occurrences = textArea.getMarkOccurrencesColor();
        Color bracketBackground = textArea.getMatchedBracketBGColor();
        Color bracketBorder = textArea.getMatchedBracketBorderColor();
        Color hyperlink = textArea.getHyperlinkForeground();
        boolean highlightSecondaryLanguages = textArea.getHighlightSecondaryLanguages();
        boolean useSelectedTextColor = textArea.getUseSelectedTextColor();
        return () -> {
            textArea.restoreDefaultSyntaxScheme();
            textArea.setCurrentLineHighlightColor(currentLine);
            textArea.setMarkAllHighlightColor(searchMatch);
            textArea.setMarkOccurrencesColor(occurrences);
            textArea.setMatchedBracketBGColor(bracketBackground);
            textArea.setMatchedBracketBorderColor(bracketBorder);
            textArea.setHyperlinkForeground(hyperlink);
            textArea.setHighlightSecondaryLanguages(highlightSecondaryLanguages);
            textArea.setUseSelectedTextColor(useSelectedTextColor);
        };
    }

    private static void setForeground(SyntaxScheme scheme, Color color, int... tokens) {
        for (int token : tokens)
            scheme.getStyle(token).foreground = color;
    }
}
