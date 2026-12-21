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

package com.mucommander.ui.dialog.calculator;

import com.mucommander.commons.util.ui.dialog.FocusDialog;
import com.mucommander.translator.Translator;
import com.mucommander.ui.dialog.calculator.CalculatorExpression.CalculationException;
import com.mucommander.ui.dialog.calculator.CalculatorExpression.Mode;
import com.mucommander.ui.dnd.ClipboardSupport;
import com.mucommander.ui.theme.Theme;
import com.mucommander.ui.theme.ThemeManager;
import com.mucommander.ui.theme.UiScale;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicGraphicsUtils;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.datatransfer.StringSelection;
import java.awt.geom.RoundRectangle2D;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** A number-base calculator with selectable, copyable results. */
public final class CalculatorDialog extends FocusDialog {
    private final JTextField expression = new JTextField(32);
    private final JLabel modeHint = new JLabel();
    private final JLabel status = new JLabel(" ");
    private final Map<Mode, JToggleButton> modeButtons = new EnumMap<>(Mode.class);
    private final Map<Mode, JTextField> results = new EnumMap<>(Mode.class);
    private final Map<Mode, JButton> copyButtons = new EnumMap<>(Mode.class);
    private Mode mode = Mode.DEC;

    public CalculatorDialog(Frame owner) {
        super(owner, Translator.get("Calculator.label"), owner);

        JPanel content = (JPanel) getContentPane();
        content.setLayout(new BorderLayout(0, 12));
        content.setBorder(BorderFactory.createEmptyBorder(15, 16, 11, 16));
        content.add(createInputPanel(), BorderLayout.NORTH);
        content.add(createResultsPanel(), BorderLayout.CENTER);

        JButton calculate = new JButton(text("calculate"));
        calculate.addActionListener(event -> calculate());
        JButton close = new JButton(Translator.get("close"));
        close.addActionListener(event -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 8, 0));
        buttons.add(close);
        buttons.add(calculate);

        JPanel footer = new JPanel(new BorderLayout(0, 8));
        footer.add(status, BorderLayout.NORTH);
        footer.add(buttons, BorderLayout.SOUTH);
        content.add(footer, BorderLayout.SOUTH);

        expression.addActionListener(event -> calculate());
        expression.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent event) { clearResults(); }
            public void removeUpdate(DocumentEvent event) { clearResults(); }
            public void changedUpdate(DocumentEvent event) { clearResults(); }
        });
        selectMode(Mode.DEC);
        getRootPane().setDefaultButton(calculate);
        setInitialFocusComponent(expression);
    }

    private JPanel createInputPanel() {
        JPanel input = new JPanel();
        input.setLayout(new BoxLayout(input, BoxLayout.PAGE_AXIS));
        JPanel modes = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 0));
        modes.setAlignmentX(LEFT_ALIGNMENT);
        modes.add(new JLabel(text("input_base")));
        ButtonGroup group = new ButtonGroup();
        for (Mode base : Mode.values()) {
            JToggleButton button = new BaseButton(base.name());
            modeButtons.put(base, button);
            group.add(button);
            modes.add(button);
            button.addActionListener(event -> selectMode(base));
        }
        input.add(modes);
        input.add(Box.createVerticalStrut(8));
        JLabel expressionLabel = new JLabel(text("expression"));
        expressionLabel.setLabelFor(expression);
        input.add(expressionLabel);
        input.add(Box.createVerticalStrut(4));
        expression.setAlignmentX(LEFT_ALIGNMENT);
        expression.setFont(monospace(expression.getFont()));
        input.add(expression);
        input.add(Box.createVerticalStrut(6));
        input.add(modeHint);
        input.add(Box.createVerticalStrut(3));
        input.add(new JLabel(text("operators")));
        return input;
    }

    private JPanel createResultsPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(text("results")),
                BorderFactory.createEmptyBorder(4, 6, 6, 6)));
        GridBagConstraints cell = new GridBagConstraints();
        cell.gridy = 0;
        cell.fill = GridBagConstraints.HORIZONTAL;
        cell.insets = new Insets(3, 5, 3, 5);
        for (Mode base : Mode.values()) {
            JTextField result = new JTextField(28);
            result.setEditable(false);
            // Keep the text and surface paired with the input field. Aqua can otherwise
            // substitute its own light background for a read-only field.
            result.setBackground(new Color(expression.getBackground().getRGB(), true));
            result.setForeground(expression.getForeground());
            result.setFont(monospace(result.getFont()));
            results.put(base, result);

            JLabel label = new JLabel(base.name());
            label.setLabelFor(result);
            JButton copy = new JButton(Translator.get("copy"));
            copy.getAccessibleContext().setAccessibleName(Translator.get("calculator.copy_base", base.name()));
            copy.addActionListener(event -> ClipboardSupport.setClipboardContents(new StringSelection(result.getText())));
            copyButtons.put(base, copy);

            cell.gridx = 0;
            cell.weightx = 0;
            panel.add(label, cell);
            cell.gridx++;
            cell.weightx = 1;
            panel.add(result, cell);
            cell.gridx++;
            cell.weightx = 0;
            panel.add(copy, cell);
            cell.gridy++;
        }
        return panel;
    }

    private void selectMode(Mode selected) {
        mode = selected;
        modeButtons.get(mode).setSelected(true);
        modeHint.setText(text("mode_" + mode.name().toLowerCase(Locale.ROOT)));
        clearResults();
    }

    private void clearResults() {
        for (Mode base : Mode.values()) {
            results.get(base).setText("");
            copyButtons.get(base).setEnabled(false);
        }
        status.setText(" ");
    }

    private void calculate() {
        clearResults();
        if (expression.getText().isBlank()) {
            expression.requestFocusInWindow();
            return;
        }
        try {
            BigDecimal value = CalculatorExpression.evaluate(expression.getText(), mode);
            for (Mode base : Mode.values()) {
                String formatted = base.format(value);
                JTextField result = results.get(base);
                result.setText(formatted);
                result.setCaretPosition(0);
                copyButtons.get(base).setEnabled(!formatted.isEmpty());
            }
            if (results.get(Mode.HEX).getText().isEmpty()) {
                status.setText(text("fractional_result"));
            }
        } catch (CalculationException e) {
            status.setText(text(e.error().name().toLowerCase(Locale.ROOT)));
        }
    }

    /** Paints the latched state with the theme's selection colors, including under Aqua. */
    private static final class BaseButton extends JToggleButton {
        BaseButton(String label) {
            super(label);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            if (!isSelected() || !isEnabled()) {
                super.paintComponent(graphics);
                return;
            }

            Color background = ThemeManager.getCurrentColor(Theme.FILE_TABLE_SELECTED_BACKGROUND_COLOR);
            Color foreground = ThemeManager.getCurrentColor(Theme.FILE_SELECTED_FOREGROUND_COLOR);
            if (contrast(foreground, background) < 4.5) {
                if (luminance(foreground) > luminance(background)) {
                    background = background.darker();
                } else {
                    foreground = foreground.darker();
                }
                if (contrast(foreground, background) < 4.5) {
                    foreground = contrast(Color.BLACK, background) >= 4.5 ? Color.BLACK : Color.WHITE;
                }
            }
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int arc = UiScale.scale(9);
                // Aqua paints its rounded button face inside the component's outer padding.
                boolean aqua = "Aqua".equals(UIManager.getLookAndFeel().getID());
                int xInset = aqua ? UiScale.scale(7) : 1;
                int yInset = aqua ? UiScale.scale(4) : 1;
                var surface = new RoundRectangle2D.Float(xInset, yInset,
                        getWidth() - 2 * xInset - 1, getHeight() - 2 * yInset - 1, arc, arc);
                g.setColor(background);
                g.fill(surface);
                // A darker top edge and a lower label give the selected button an inset appearance.
                var clip = g.getClip();
                g.clip(surface);
                g.setColor(background.darker());
                g.fillRect(xInset, yInset, getWidth() - 2 * xInset, UiScale.scale(3));
                g.setClip(clip);
                g.draw(surface);

                g.setColor(foreground);
                if (isFocusOwner() && isFocusPainted()) {
                    int focusX = xInset + UiScale.scale(3);
                    int focusY = yInset + UiScale.scale(3);
                    g.drawRoundRect(focusX, focusY, getWidth() - 2 * focusX - 1, getHeight() - 2 * focusY - 1, arc, arc);
                }
                g.setFont(getFont());
                var metrics = g.getFontMetrics();
                String label = getText();
                float x = (getWidth() - metrics.stringWidth(label)) / 2f;
                float y = (getHeight() + metrics.getAscent() - metrics.getDescent()) / 2f + UiScale.scale(1);
                BasicGraphicsUtils.drawStringUnderlineCharAt(this, g, label, getDisplayedMnemonicIndex(), x, y);
            } finally {
                g.dispose();
            }
        }

        private static double contrast(Color first, Color second) {
            double a = luminance(first);
            double b = luminance(second);
            return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
        }

        private static double luminance(Color color) {
            return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen()) + 0.0722 * linear(color.getBlue());
        }

        private static double linear(int value) {
            double channel = value / 255.0;
            return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
        }

        @Override
        protected void paintBorder(Graphics graphics) {
            if (!isSelected() || !isEnabled()) {
                super.paintBorder(graphics);
            }
        }
    }

    private static Font monospace(Font font) {
        return new Font(Font.MONOSPACED, font.getStyle(), font.getSize());
    }

    private static String text(String key) {
        return Translator.get("calculator." + key);
    }
}
