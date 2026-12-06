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
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.mucommander.translator.Translator;

final class FileFilterBar extends JPanel {
    private final JTextField input = new JTextField();
    private final JLabel results = new JLabel();
    private final JButton clear = new JButton("×");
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
        trailing.add(results, BorderLayout.CENTER);
        trailing.add(clear, BorderLayout.LINE_END);
        add(trailing, BorderLayout.LINE_END);

        String clearLabel = Translator.get("file_filter.clear");
        clear.setToolTipText(clearLabel);
        clear.getAccessibleContext().setAccessibleName(clearLabel);
        clear.addActionListener(event -> dismiss(onReturnToFiles));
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
                expression = new FilenameFilterExpression(input.getText());
                onFilterChange.accept(expression);
            }
        });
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
