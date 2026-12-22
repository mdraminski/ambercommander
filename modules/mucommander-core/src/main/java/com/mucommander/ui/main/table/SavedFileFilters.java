/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main.table;

import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;

import com.mucommander.commons.conf.ConfigurationException;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.translator.Translator;
import net.minidev.json.JSONValue;

final class SavedFileFilters {
    private SavedFileFilters() {
    }

    static Map<String, String> read() {
        var filters = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        String json = MuConfigurations.getPreferences().getVariable(MuPreference.SAVED_FILE_FILTERS);
        // An empty saved map means the user removed every filter.
        if (json == null) {
            filters.put(Translator.get("file_filter.default_images"),
                    "*.jpg, *.jpeg, *.png, *.heic, *.heif, *.webp, *.gif, *.tif, *.tiff, *.bmp, *.svg");
            filters.put(Translator.get("file_filter.default_text"), "*.txt, *.md, *.markdown, *.rst, *.rtf");
            filters.put(Translator.get("file_filter.default_pdf"), "*.pdf");
            return filters;
        }

        Object value = JSONValue.parse(json);
        if (value instanceof Map<?, ?>) {
            var values = (Map<?, ?>) value;
            values.forEach((name, pattern) -> {
                if (name instanceof String && pattern instanceof String
                        && !((String) name).isBlank() && new FilenameFilterExpression((String) pattern).isActive()) {
                    filters.put((String) name, (String) pattern);
                }
            });
        }
        return filters;
    }

    static void write(Map<String, String> filters) throws IOException, ConfigurationException {
        var preferences = MuConfigurations.getPreferences();
        String previousValue = preferences.getVariable(MuPreference.SAVED_FILE_FILTERS);
        if (preferences.setVariable(MuPreference.SAVED_FILE_FILTERS, JSONValue.toJSONString(filters))) {
            try {
                MuConfigurations.savePreferences();
            } catch (IOException | ConfigurationException e) {
                preferences.setVariable(MuPreference.SAVED_FILE_FILTERS, previousValue);
                throw e;
            }
        }
    }
}
