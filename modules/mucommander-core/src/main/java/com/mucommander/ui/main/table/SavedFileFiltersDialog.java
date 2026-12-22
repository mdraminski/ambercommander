/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main.table;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

import com.mucommander.commons.conf.ConfigurationException;
import com.mucommander.translator.Translator;
import com.mucommander.ui.dialog.InformationDialog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class SavedFileFiltersDialog {
    private static final Logger LOGGER = LoggerFactory.getLogger(SavedFileFiltersDialog.class);

    private SavedFileFiltersDialog() {
    }

    static void saveCurrent(Component parent, Map<String, String> filters, String pattern) {
        String title = Translator.get("file_filter.save_current");
        JTextField nameField = new JTextField(22);
        JPanel fields = new JPanel(new GridLayout(0, 1, 0, 4));
        fields.add(label("file_filter.save_name", nameField));
        fields.add(nameField);
        JTextField expression = new JTextField(pattern, 24);
        expression.setEditable(false);
        fields.add(label("file_filter.pattern", expression));
        fields.add(expression);
        if (changeFilter(parent, title, fields, nameField, expression, filters, null)) {
            write(parent, filters);
        }
    }

    static void manage(Component parent, Map<String, String> filters) {
        JList<String> names = new JList<>();
        names.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        names.setVisibleRowCount(6);
        DefaultListCellRenderer renderer = new DefaultListCellRenderer();
        renderer.putClientProperty("html.disable", true);
        names.setCellRenderer(renderer);

        JTextField preview = new JTextField(28);
        preview.setEditable(false);
        JPanel pattern = new JPanel(new BorderLayout(8, 0));
        pattern.add(label("file_filter.pattern", preview), BorderLayout.LINE_START);
        pattern.add(preview, BorderLayout.CENTER);

        JButton edit = new JButton(Translator.get("edit"));
        JButton delete = new JButton(Translator.get("delete"));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
        buttons.add(edit);
        buttons.add(delete);

        JPanel footer = new JPanel(new BorderLayout(0, 8));
        footer.add(pattern, BorderLayout.CENTER);
        footer.add(buttons, BorderLayout.SOUTH);
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        panel.add(new JScrollPane(names), BorderLayout.CENTER);
        panel.add(footer, BorderLayout.SOUTH);

        names.addListSelectionListener(event -> {
            String selected = names.getSelectedValue();
            edit.setEnabled(selected != null);
            delete.setEnabled(selected != null);
            preview.setText(selected == null ? "" : filters.get(selected));
        });
        edit.addActionListener(event -> {
            String selected = names.getSelectedValue();
            JTextField name = new JTextField(selected, 24);
            JTextField expression = new JTextField(filters.get(selected), 24);
            JPanel fields = new JPanel(new GridLayout(0, 1, 0, 4));
            fields.add(label("file_filter.save_name", name));
            fields.add(name);
            fields.add(label("file_filter.pattern", expression));
            fields.add(expression);
            if (changeFilter(panel, Translator.get("file_filter.edit_saved"), fields, name, expression, filters, selected)) {
                names.setListData(filters.keySet().toArray(new String[0]));
                names.setSelectedValue(name.getText().strip(), true);
            }
        });
        delete.addActionListener(event -> {
            int index = names.getSelectedIndex();
            filters.remove(names.getSelectedValue());
            names.setListData(filters.keySet().toArray(new String[0]));
            names.setSelectedIndex(Math.min(index, filters.size() - 1));
        });

        names.setListData(filters.keySet().toArray(new String[0]));
        names.setSelectedIndex(0);
        if (JOptionPane.showConfirmDialog(parent, panel, Translator.get("file_filter.manage_saved"),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            write(parent, filters);
        }
    }

    private static boolean changeFilter(Component parent, String title, JPanel fields, JTextField nameField,
                                        JTextField patternField, Map<String, String> filters, String originalName) {
        while (JOptionPane.showConfirmDialog(parent, fields, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            String name = nameField.getText().strip();
            String pattern = patternField.getText().strip();
            if (name.isEmpty()) {
                InformationDialog.showErrorDialog(parent, Translator.get("file_filter.name_required"));
            } else if (filters.containsKey(name) && !name.equalsIgnoreCase(originalName)) {
                InformationDialog.showErrorDialog(parent, Translator.get("file_filter.name_in_use"));
            } else if (!new FilenameFilterExpression(pattern).isActive()) {
                InformationDialog.showErrorDialog(parent, Translator.get("file_filter.pattern_required"));
            } else {
                if (originalName != null) {
                    filters.remove(originalName);
                }
                filters.put(name, pattern);
                return true;
            }
        }
        return false;
    }

    private static JLabel label(String key, Component field) {
        JLabel label = new JLabel(Translator.get(key));
        label.setLabelFor(field);
        return label;
    }

    private static void write(Component parent, Map<String, String> filters) {
        try {
            SavedFileFilters.write(filters);
        } catch (IOException | ConfigurationException e) {
            LOGGER.warn("Could not save file filters", e);
            InformationDialog.showErrorDialog(parent, Translator.get("write_error"),
                    Translator.get("cannot_write_file", "preferences.xml"));
        }
    }
}
