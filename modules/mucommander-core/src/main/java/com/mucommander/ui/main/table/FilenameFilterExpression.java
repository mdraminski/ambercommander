/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main.table;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** A comma-separated OR of filename fragments and whole-name wildcard patterns. */
final class FilenameFilterExpression {
    private final List<Predicate<String>> terms;

    FilenameFilterExpression(String input) {
        terms = Arrays.stream(normalize(input).split(","))
                .map(String::strip)
                .filter(term -> !term.isEmpty())
                .map(FilenameFilterExpression::compileTerm)
                .collect(Collectors.toList());
    }

    boolean isActive() {
        return !terms.isEmpty();
    }

    boolean matches(String filename) {
        if (!isActive())
            return true;
        String name = normalize(filename);
        for (Predicate<String> term : terms) {
            if (term.test(name))
                return true;
        }
        return false;
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFC);
    }

    private static Predicate<String> compileTerm(String term) {
        if (term.indexOf('*') == -1 && term.indexOf('?') == -1)
            return name -> name.contains(term);
        int[] pattern = term.codePoints().toArray();
        return name -> matchesWildcard(pattern, name);
    }

    private static boolean matchesWildcard(int[] pattern, String name) {
        int token = 0;
        int offset = 0;
        int star = -1;
        int starEnd = 0;
        while (offset < name.length()) {
            int character = name.codePointAt(offset);
            if (token < pattern.length && pattern[token] == '*') {
                star = token++;
                starEnd = offset;
            } else if (token < pattern.length && (pattern[token] == '?' || pattern[token] == character)) {
                token++;
                offset += Character.charCount(character);
            } else if (star != -1) {
                // Extend the last '*' by one character and retry the suffix.
                starEnd += Character.charCount(name.codePointAt(starEnd));
                offset = starEnd;
                token = star + 1;
            } else {
                return false;
            }
        }
        while (token < pattern.length && pattern[token] == '*')
            token++;
        return token == pattern.length;
    }
}
