/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main.table;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.mucommander.translator.Translator;

final class FileFilterBar extends JPanel {
    private final JTextField input = new JTextField();
    private final JButton savedFilters = new JButton(Translator.get("file_filter.saved"));
    private final JLabel results = new JLabel();
    private final JButton clear = new JButton("×");
    private boolean replacingInput;
    private FilenameFilterExpression expression = new FilenameFilterExpression("");

    FileFilterBar(Consumer<FilenameFilterExpression> onFilterChange, Runnable onReturnToFiles,
                  FocusListener panelFocusListener) {
        super(new BorderLayout(8, 0));
        setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        JLabel label = new JLabel(Translator.get("file_filter.label"));
        label.setLabelFor(input);
        input.setToolTipText(Translator.get("file_filter.hint"));
        input.addFocusListener(panelFocusListener);
        add(label, BorderLayout.LINE_START);
        add(input, BorderLayout.CENTER);

        JPanel trailing = new JPanel(new BorderLayout(8, 0));
        trailing.setOpaque(false);
        trailing.add(results, BorderLayout.LINE_START);
        trailing.add(savedFilters, BorderLayout.CENTER);
        trailing.add(clear, BorderLayout.LINE_END);
        add(trailing, BorderLayout.LINE_END);

        String clearLabel = Translator.get("file_filter.clear");
        clear.setToolTipText(clearLabel);
        clear.getAccessibleContext().setAccessibleName(clearLabel);
        clear.addActionListener(event -> dismiss(onReturnToFiles));
        savedFilters.addFocusListener(panelFocusListener);
        savedFilters.addActionListener(event -> showSavedFilters(onFilterChange, onReturnToFiles));
        input.addActionListener(event -> onReturnToFiles.run());
        getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeFileFilter");
        getActionMap().put("closeFileFilter", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                dismiss(onReturnToFiles);
            }
        });

        input.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                filterChanged();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                filterChanged();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                filterChanged();
            }

            private void filterChanged() {
                if (!replacingInput) {
                    applyInput(onFilterChange);
                }
            }
        });
    }

    private void showSavedFilters(Consumer<FilenameFilterExpression> onFilterChange, Runnable onReturnToFiles) {
        JPopupMenu menu = new JPopupMenu();
        var filters = SavedFileFilters.read();
        filters.forEach((name, pattern) -> {
            JMenuItem item = new JMenuItem();
            item.putClientProperty("html.disable", true);
            item.setText(name);
            item.addActionListener(event -> {
                replacingInput = true;
                try {
                    input.setText(pattern);
                } finally {
                    replacingInput = false;
                }
                applyInput(onFilterChange);
                onReturnToFiles.run();
            });
            menu.add(item);
        });
        if (!filters.isEmpty()) {
            menu.addSeparator();
        }

        JMenuItem save = new JMenuItem(Translator.get("file_filter.save_current"));
        save.setEnabled(expression.isActive());
        save.addActionListener(event -> SavedFileFiltersDialog.saveCurrent(this, filters, input.getText()));
        menu.add(save);

        JMenuItem manage = new JMenuItem(Translator.get("file_filter.manage_saved"));
        manage.setEnabled(!filters.isEmpty());
        manage.addActionListener(event -> SavedFileFiltersDialog.manage(this, filters));
        menu.add(manage);
        menu.show(savedFilters, Math.min(0, savedFilters.getWidth() - menu.getPreferredSize().width),
                savedFilters.getHeight());
    }

    private void applyInput(Consumer<FilenameFilterExpression> onFilterChange) {
        expression = new FilenameFilterExpression(input.getText());
        onFilterChange.accept(expression);
    }

    void open() {
        setVisible(true);
        input.requestFocusInWindow();
        input.selectAll();
    }

    void showResults(int matching, int total) {
        results.setText(expression.isActive() && matching == 0
                ? Translator.get("file_filter.no_matches")
                : Translator.get("file_filter.results", matching, total));
    }

    private void dismiss(Runnable onReturnToFiles) {
        input.setText("");
        setVisible(false);
        onReturnToFiles.run();
    }
}
