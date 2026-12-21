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

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.HashMap;
import java.util.Map;

import javax.swing.JComponent;
import javax.swing.LookAndFeel;
import javax.swing.Painter;
import javax.swing.JSplitPane;
import javax.swing.UIDefaults;
import javax.swing.UIManager;
import javax.swing.BorderFactory;
import javax.swing.border.EtchedBorder;
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.plaf.metal.MetalTheme;
import javax.swing.plaf.metal.OceanTheme;
import javax.swing.plaf.nimbus.AbstractRegionPainter;
import javax.swing.plaf.nimbus.NimbusLookAndFeel;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatIntelliJLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

/** Optional Swing palette associated with a theme. */
public enum ThemeAppearance {
    NATIVE(null, false, null, null, null, null, null, null),
    AMBER_DARK("amber-dark", true, "#202226", "#FFFFFF", "#2B2E33", "#282B30", "#FFB454", "#20160D"),
    AMBER_LIGHT("amber-light", false, "#F2F4F7", "#20242B", "#FFFFFF", "#FFFFFF", "#FFB454", "#20160D"),
    COMMANDER_CLASSIC("commander-classic", false, "#AAAAAA", "#000000", "#AAAAAA", "#00AAAA", "#00AAAA", "#0000AA");

    private static final String LIGHT_DIVIDER_ARROW = "#797C80";
    private static final String LIGHT_DISABLED_DIVIDER_ARROW = "#A7AFBA";

    private static final MetalTheme DARK_METAL = new OceanTheme() {
        // Metal paints several borders and the divider using the theme directly.
        @Override protected ColorUIResource getWhite() { return color("#60656D"); }
        @Override public ColorUIResource getControlInfo() { return color("#CFD3D9"); }
        @Override public ColorUIResource getControl() { return color("#2A2D32"); }
        @Override public ColorUIResource getControlHighlight() { return color("#51555C"); }
        @Override public ColorUIResource getControlShadow() { return color("#3D4148"); }
        @Override public ColorUIResource getControlDarkShadow() { return color("#292C31"); }
        @Override public ColorUIResource getPrimaryControl() { return color("#393D44"); }
        @Override public ColorUIResource getPrimaryControlHighlight() { return color("#62666E"); }
        @Override public ColorUIResource getPrimaryControlShadow() { return color("#51555C"); }
        @Override public ColorUIResource getPrimaryControlDarkShadow() { return color("#454950"); }
    };

    private final String id;
    private final boolean dark;
    private final String background;
    private final String foreground;
    private final String surface;
    private final String menu;
    private final String selection;
    private final String selectionText;

    ThemeAppearance(String id, boolean dark, String background, String foreground, String surface,
                    String menu, String selection, String selectionText) {
        this.id = id;
        this.dark = dark;
        this.background = background;
        this.foreground = foreground;
        this.surface = surface;
        this.menu = menu;
        this.selection = selection;
        this.selectionText = selectionText;
    }

    static ThemeAppearance fromId(String id) {
        for (ThemeAppearance appearance : values()) {
            if (appearance.id != null && appearance.id.equals(id)) {
                return appearance;
            }
        }
        return NATIVE;
    }

    String getId() {
        return id;
    }

    public boolean usesPresetLookAndFeel(String preferred) {
        return this == COMMANDER_CLASSIC || (this != NATIVE && preferred == null);
    }

    public FlatLaf createLookAndFeel() {
        FlatLaf lookAndFeel = dark ? new FlatDarkLaf() : new FlatLightLaf();
        configureFlatLookAndFeel(lookAndFeel);
        return lookAndFeel;
    }

    public static MetalTheme prepareMetalTheme(ThemeAppearance appearance, boolean metal, MetalTheme previousTheme) {
        if (metal && appearance == AMBER_DARK) {
            if (MetalLookAndFeel.getCurrentTheme() != DARK_METAL) {
                MetalTheme original = MetalLookAndFeel.getCurrentTheme();
                MetalLookAndFeel.setCurrentTheme(DARK_METAL);
                return original;
            }
        } else if (previousTheme != null) {
            MetalLookAndFeel.setCurrentTheme(previousTheme);
            return null;
        }
        return previousTheme;
    }

    private String accent() {
        return this == AMBER_LIGHT ? "#9A4100" : selection;
    }

    public void configureFlatLookAndFeel(FlatLaf lookAndFeel) {
        var defaults = new HashMap<>(Map.ofEntries(
                Map.entry("@background", background),
                Map.entry("@foreground", foreground),
                Map.entry("@componentBackground", surface),
                Map.entry("@buttonBackground", surface),
                Map.entry("@menuBackground", menu),
                Map.entry("@selectionBackground", selection),
                Map.entry("@selectionForeground", selectionText),
                Map.entry("@accentColor", accent()),
                Map.entry("AmberCommander.iconRolloverForeground", this == COMMANDER_CLASSIC ? selectionText : accent()),
                Map.entry("@accentButtonDefaultBackground", selection),
                Map.entry("Button.default.foreground", selectionText),
                Map.entry("ToolBar.background", background),
                Map.entry("TableHeader.background", this == COMMANDER_CLASSIC ? "#0000AA" : surface),
                Map.entry("TableHeader.foreground", this == COMMANDER_CLASSIC ? "#55FFFF" : foreground),
                Map.entry("TitlePane.background", background),
                Map.entry("TitlePane.foreground", foreground)
        ));
        if (this == AMBER_DARK || this == AMBER_LIGHT) {
            StringBuilder commandBarStyle = new StringBuilder("arc: 8; margin: 3,7,3,7;");
            commandBarColors().forEach((key, color) -> commandBarStyle.append(key).append(": ").append(color).append(';'));
            defaults.put("[style]Button.amberCommandBar", commandBarStyle.toString());
            defaults.put("@disabledForeground", dark ? "#B2B7C0" : "#5B6370");
            if (lookAndFeel.getClass() == FlatLightLaf.class || lookAndFeel.getClass() == FlatIntelliJLaf.class) {
                defaults.put("SplitPaneDivider.gripColor", "shade(@foreground,7%)");
            }
            if (lookAndFeel.getClass() == FlatDarkLaf.class || lookAndFeel.getClass() == FlatLightLaf.class) {
                defaults.put("[style]SplitPane.amberMainDivider", dark
                        ? "arrowType: triangle; oneTouchArrowColor: #D4D4D4"
                        : "arrowType: triangle");
            }
            if (dark) {
                defaults.put("Component.borderColor", "#737C88");
                defaults.put("Component.disabledBorderColor", "#4B515B");
                defaults.put("Button.borderColor", "#737C88");
                defaults.put("TabbedPane.contentAreaColor", "#68717D");
                defaults.put("SplitPane.background", "#3B4048");
                defaults.put("ScrollBar.track", "#2C3036");
                defaults.put("ScrollBar.thumb", "#747D89");
                defaults.put("ScrollBar.hoverThumbColor", "#88929F");
                defaults.put("ScrollBar.pressedThumbColor", "#A2ACB8");
                defaults.put("Button.default.background", selection);
                defaults.put("Button.default.focusedBackground", selection);
                defaults.put("Button.default.hoverBackground", "lighten(" + selection + ",5%)");
                defaults.put("Button.default.pressedBackground", "darken(" + selection + ",8%)");
            }
            defaults.put("AmberCommander.commandBarGap", "4");
            defaults.put("TabbedPane.background", dark ? "#2A2D32" : "#E4E8EE");
            defaults.put("TabbedPane.selectedBackground", dark ? "#454B54" : "#FFE2BA");
            defaults.put("TabbedPane.underlineColor", accent());
            defaults.put("TabbedPane.inactiveUnderlineColor", accent());
            defaults.put("TabbedPane.tabSelectionHeight", "3");
            defaults.put("TabbedPane.showTabSeparators", "true");
            defaults.put("TabbedPane.tabSeparatorColor", dark ? "#555B64" : "#A2ABB8");
        }
        lookAndFeel.setExtraDefaults(defaults);
    }

    private Map<String, String> commandBarColors() {
        return Map.ofEntries(
                Map.entry("background", dark ? "#2B2E33" : "#FFFFFF"),
                Map.entry("borderColor", dark ? "#626973" : "#808996"),
                Map.entry("hoverBackground", dark ? "#30353D" : "#FFF3E2"),
                Map.entry("pressedBackground", dark ? "#3E444D" : "#FFE1B7"),
                Map.entry("hoverBorderColor", accent()),
                Map.entry("disabledBackground", dark ? "#202327" : "#E8EBF0"),
                Map.entry("disabledBorderColor", dark ? "#42474F" : "#A2ABB8"),
                Map.entry("disabledText", dark ? "#B2B7C0" : "#5B6370")
        );
    }

    /** Recolors Swing defaults while leaving the selected look and feel's delegates installed. */
    public void applySwingPalette(LookAndFeel lookAndFeel, Map<String, Object> nimbusOverrides) {
        UIDefaults defaults = UIManager.getLookAndFeelDefaults();
        putColors(defaults, background, "control", "Panel.background", "RootPane.background",
                "Viewport.background", "ScrollPane.background", "ToolBar.background", "OptionPane.background");
        putColors(defaults, foreground, "controlText", "textText", "Label.foreground", "Panel.foreground",
                "TitledBorder.titleColor", "OptionPane.messageForeground");
        putColors(defaults, surface, "TextField.background", "FormattedTextField.background", "TextArea.background",
                "TextPane.background", "EditorPane.background", "List.background", "Tree.background", "TableHeader.background");
        putColors(defaults, foreground, "TextField.foreground", "FormattedTextField.foreground", "TextArea.foreground",
                "TextPane.foreground", "EditorPane.foreground", "TextField.caretForeground", "TextArea.caretForeground",
                "List.foreground", "Tree.textForeground", "TableHeader.foreground", "TabbedPane.foreground");
        putColors(defaults, selection, "textHighlight", "TextField.selectionBackground", "TextArea.selectionBackground",
                "TextPane.selectionBackground", "EditorPane.selectionBackground", "List.selectionBackground", "Tree.selectionBackground");
        putColors(defaults, selectionText, "textHighlightText", "TextField.selectionForeground", "TextArea.selectionForeground",
                "TextPane.selectionForeground", "EditorPane.selectionForeground", "List.selectionForeground", "Tree.selectionForeground");
        putColors(defaults, accent(), "AmberCommander.iconRolloverForeground");
        defaults.put("AmberCommander.commandBarGap", 4);
        putColors(defaults, foreground, "AmberCommander.commandBar.foreground");
        commandBarColors().forEach((key, color) -> putColors(defaults, color, "AmberCommander.commandBar." + key));

        if (lookAndFeel.isNativeLookAndFeel()) {
            // The macOS painters keep their system button and selected-tab surfaces.
            putColors(defaults, foreground, "TabbedPane.nonSelectedTabTitleNormalColor",
                    "CheckBox.foreground", "RadioButton.foreground");
            putColors(defaults, "#303030", "Button.disabledText");
            if (dark && "Aqua".equals(lookAndFeel.getID())) {
                defaults.put("AmberCommander.darkAquaDialogControls", true);
                putColors(defaults, "#111316", "Button.foreground", "ToggleButton.foreground");
                putColors(defaults, "#272A2F", "ToolBar.background");
                putColors(defaults, "#F2F4F7", "AmberCommander.aquaNavigationIconForeground");
                putColors(defaults, "#9FAAB8", "AmberCommander.aquaNavigationDisabledIconForeground");
                putColors(defaults, "#929AA4", "AmberCommander.aquaTabCloseBackground");
                putColors(defaults, "#292D33", "AmberCommander.aquaFilePaneBackground", "SplitPane.background");
                putColors(defaults, "#545B65", "AmberCommander.aquaTableHeaderSeparator");
                putColors(defaults, "#353940", "AmberCommander.aquaTabBackground");
                putColors(defaults, "#656B75", "AmberCommander.aquaTabOutline");
                putColors(defaults, "#838B97", "AmberCommander.aquaDividerGrip");
                putColors(defaults, "#CFD5DE", "AmberCommander.aquaDividerArrow");
                putColors(defaults, "#767F8B", "AmberCommander.aquaDividerDisabledArrow");
                putColors(defaults, selectionText, "AmberCommander.aquaSelectedTabForeground");
                String scrollbarUiClass = AmberDarkAquaScrollBarUI.class.getName();
                defaults.put("ScrollBarUI", scrollbarUiClass);
                defaults.put(scrollbarUiClass, AmberDarkAquaScrollBarUI.class);
                defaults.put("ScrollBar.width", 15);
            } else if (this == AMBER_LIGHT && "Aqua".equals(lookAndFeel.getID())) {
                putColors(defaults, "#969EAA", "AmberCommander.aquaDividerGrip");
                putColors(defaults, "#626B78", "AmberCommander.aquaDividerArrow");
                putColors(defaults, "#929AA5", "AmberCommander.aquaDividerDisabledArrow");
            }
        } else {
            putColors(defaults, menu, "MenuBar.background", "PopupMenu.background", "Menu.background", "MenuItem.background",
                    "CheckBoxMenuItem.background", "RadioButtonMenuItem.background");
            putColors(defaults, foreground, "Menu.foreground", "MenuItem.foreground", "CheckBoxMenuItem.foreground",
                    "RadioButtonMenuItem.foreground", "Button.foreground", "ToggleButton.foreground", "CheckBox.foreground",
                    "RadioButton.foreground", "ComboBox.foreground");
            putColors(defaults, surface, "Button.background", "ToggleButton.background", "ComboBox.background");
            putColors(defaults, background, "CheckBox.background", "RadioButton.background");
            for (String item : new String[]{"Menu", "MenuItem", "CheckBoxMenuItem", "RadioButtonMenuItem"}) {
                putColors(defaults, selection, item + ".selectionBackground");
                putColors(defaults, selectionText, item + ".selectionForeground");
            }
        }

        if (lookAndFeel instanceof MetalLookAndFeel) {
            // Ocean's baked-in gradients otherwise replace the supplied button and menu colors.
            for (String key : new String[]{"Button.gradient", "ToggleButton.gradient", "MenuBar.gradient"}) {
                defaults.remove(key);
            }
            putColors(defaults, dark ? "#B2B7C0" : "#5B6370", "Button.disabledText", "Label.disabledForeground");
            putColors(defaults, dark ? "#555B64" : "#A2ABB8", "Button.disabledBorder", "Button.shadow",
                    "Button.darkShadow", "TabbedPane.darkShadow", "TabbedPane.shadow");
            putColors(defaults, dark ? "#2A2D32" : "#E4E8EE", "TabbedPane.background", "TabbedPane.unselectedBackground");
            putColors(defaults, dark ? "#42474F" : "#FFE2BA", "TabbedPane.selected", "TabbedPane.contentAreaColor",
                    "Button.select", "ToggleButton.select");
            putColors(defaults, accent(), "TabbedPane.selectHighlight", "Button.focus", "TabbedPane.focus");
            if (dark) {
                defaults.remove("ScrollBar.gradient");
                putColors(defaults, "#3D4249", "SplitPane.dividerFocusColor");
                putColors(defaults, "#60656D", "SplitPane.gripHighlight");
                putColors(defaults, "#707681", "SplitPane.focusedGripHighlight");
                installDividerArrows(defaults);
                putColors(defaults, "#535962", "TabbedPane.highlight", "TabbedPane.light",
                        "Button.toolBarBorderBackground");
                putColors(defaults, "#3B4047", "Button.disabledToolBarBorderBackground");
                putColors(defaults, "#34383F", "TabbedPane.borderHightlightColor");
                putColors(defaults, "#282C32", "ScrollBar.background", "ScrollBar.track");
                putColors(defaults, "#7C8591", "ScrollBar.thumb", "ScrollBar.thumbHighlight");
                putColors(defaults, "#535963", "ScrollBar.thumbShadow", "ScrollBar.thumbDarkShadow");
            } else if (this == AMBER_LIGHT) {
                putColors(defaults, "#C3CBD5", "SplitPane.gripHighlight");
                putColors(defaults, "#AEB8C5", "SplitPane.focusedGripHighlight");
                installDividerArrows(defaults);
            }
        }

        if (this == AMBER_DARK && "Motif".equals(lookAndFeel.getID())) {
            String buttonUiClass = AmberDarkMotifButtonUI.class.getName();
            defaults.put("ButtonUI", buttonUiClass);
            defaults.put(buttonUiClass, AmberDarkMotifButtonUI.class);
            putColors(defaults, "#ADB3BD", "Button.disabledText");
            putColors(defaults, "#3D4249", "Button.select");
            defaults.put("Button.border", new AmberDarkMotifButtonUI.ButtonBorder(defaults.getBorder("Button.border")));
            putColors(defaults, "#8C949F", "Button.focusBorder");
            String comboBoxUiClass = AmberDarkMotifComboBoxUI.class.getName();
            defaults.put("ComboBoxUI", comboBoxUiClass);
            defaults.put(comboBoxUiClass, AmberDarkMotifComboBoxUI.class);
            defaults.put("ComboBox.border", new BorderUIResource.CompoundBorderUIResource(
                    BorderFactory.createLineBorder(color("#626973")), BorderFactory.createEmptyBorder(1, 3, 1, 1)));
            putColors(defaults, "#626973", "Button.outline");
            putColors(defaults, "#49515B", "ComboBox.arrowButtonBorder", "Button.disabledBorder");
            putColors(defaults, surface, "ComboBox.buttonBackground");
            putColors(defaults, "#535A64", "ComboBox.buttonHighlight");
            putColors(defaults, "#767F8B", "ComboBox.buttonShadow");
            putColors(defaults, "#CFD5DE", "ComboBox.buttonDarkShadow", "ScrollBar.arrowForeground");
            putColors(defaults, "#767F8B", "ScrollBar.disabledArrowForeground");
            installDividerArrows(defaults);
            String scrollBarUiClass = AmberDarkMotifScrollBarUI.class.getName();
            defaults.put("ScrollBarUI", scrollBarUiClass);
            defaults.put(scrollBarUiClass, AmberDarkMotifScrollBarUI.class);
            defaults.put("ScrollBar.width", 11);
            putColors(defaults, "#6D737E", "activeCaptionBorder", "inactiveCaptionBorder");
            putColors(defaults, "#545A63", "controlHighlight", "controlLtHighlight",
                    "TabbedPane.light", "TabbedPane.highlight", "TabbedPane.unselectedTabHighlight",
                    "Separator.highlight");
            putColors(defaults, "#393D44", "controlShadow", "controlLightShadow",
                    "TabbedPane.shadow", "TabbedPane.unselectedTabShadow", "Separator.shadow");
            putColors(defaults, "#2A2C31", "controlDkShadow", "TabbedPane.darkShadow",
                    "ScrollBar.thumbDarkShadow", "ScrollBar.trackHighlight");
            // Motif uses the same highlight and shadow for the grip and its divider line.
            putColors(defaults, "#656C76", "SplitPane.highlight");
            putColors(defaults, "#4D535D", "SplitPane.shadow");
            putColors(defaults, "#30343A", "SplitPane.background", "ScrollBar.background", "ScrollBar.track");
            putColors(defaults, "#646C77", "SplitPane.activeThumb", "ScrollBar.thumb", "ScrollBar.thumbHighlight");
            putColors(defaults, "#4C535D", "ScrollBar.thumbShadow");
            putColors(defaults, "#4B525C", "AmberCommander.motifSelectedTabBackground");
            putColors(defaults, "#30343A", "TabbedPane.background", "TabbedPane.unselectedTabBackground");
            defaults.put("ScrollPane.viewportBorder", new BorderUIResource.EmptyBorderUIResource(0, 0, 0, 0));
            defaults.put("TextField.border", new BorderUIResource.CompoundBorderUIResource(
                    BorderFactory.createLineBorder(color("#59606A")), BorderFactory.createEmptyBorder(2, 4, 2, 4)));
            defaults.put("TableHeader.cellBorder", new BorderUIResource.CompoundBorderUIResource(
                    BorderFactory.createMatteBorder(0, 0, 1, 1, color("#4B515B")),
                    BorderFactory.createEmptyBorder(2, 4, 2, 4)));
        }

        if (this == AMBER_LIGHT && "Motif".equals(lookAndFeel.getID())) {
            // Motif uses a shared shadow for the grip edge and the divider line.
            putColors(defaults, "#545965", "SplitPane.shadow");
        }

        if (lookAndFeel instanceof NimbusLookAndFeel) {
            // Nimbus derives painter colors from UIManager's change notifications.
            Map.ofEntries(
                    Map.entry("control", background), Map.entry("text", foreground),
                    Map.entry("nimbusLightBackground", surface),
                    Map.entry("nimbusBase", dark ? "#373C44" : "#C2955E"),
                    Map.entry("nimbusBlueGrey", dark ? "#292D33" : "#D5DAE2"),
                    Map.entry("nimbusFocus", accent()), Map.entry("nimbusSelection", selection),
                    Map.entry("nimbusSelectionBackground", selection), Map.entry("nimbusSelectedText", selectionText),
                    Map.entry("nimbusDisabledText", dark ? "#B2B7C0" : "#5B6370")
            ).forEach((key, color) -> nimbusOverrides.put(key, UIManager.put(key, color(color))));
            putColors(defaults, foreground, "Button[Enabled].textForeground", "Button[Default].textForeground");
            putColors(defaults, selectionText, "List[Selected].textForeground",
                    "List:\"List.cellRenderer\"[Selected].textForeground", "Table[Enabled+Selected].textForeground");
            putColors(defaults, selection, "Menu[Enabled+Selected].background");
            accentNimbusSelectedTabs(defaults, nimbusOverrides);
            if (this == AMBER_DARK || this == AMBER_LIGHT) {
                installNimbusDividerArrows(defaults, nimbusOverrides);
                installNimbusDividerGrip(nimbusOverrides);
            }
        }
    }

    /** Adds the Amber Dark section outlines shared across look and feels. */
    public void applySectionPalette() {
        if (this != AMBER_DARK) {
            return;
        }

        UIDefaults defaults = UIManager.getLookAndFeelDefaults();
        LookAndFeel lookAndFeel = UIManager.getLookAndFeel();
        boolean flat = lookAndFeel instanceof FlatLaf;
        boolean legacy = lookAndFeel instanceof MetalLookAndFeel || "Motif".equals(lookAndFeel.getID());
        ColorUIResource outline = color(flat ? "#737C88" : legacy ? "#50555D" : "#555B64");
        defaults.put("TitledBorder.border", new BorderUIResource.EtchedBorderUIResource(
                EtchedBorder.LOWERED, outline, color("#343940")));
        defaults.put("ScrollPane.border", new BorderUIResource.LineBorderUIResource(outline));
        defaults.put("AmberCommander.filePaneInactiveBorder", outline);
        putColors(defaults, "#535963", "Separator.foreground");
        putColors(defaults, "#2C3036", "Separator.background", "ScrollPane.background", "Viewport.background");
    }

    private void accentNimbusSelectedTabs(UIDefaults defaults, Map<String, Object> nimbusOverrides) {
        String tab = "TabbedPane:TabbedPaneTab[";
        for (String state : new String[]{"Selected", "MouseOver+Selected", "Pressed+Selected", "Focused+Selected",
                "Focused+MouseOver+Selected", "Focused+Pressed+Selected"}) {
            String key = tab + state + "].backgroundPainter";
            Object painter = defaults.get(key);
            if (painter instanceof AbstractRegionPainter) {
                Painter<JComponent> accented = nimbusSelectedTabPainter((AbstractRegionPainter) painter, state.contains("Pressed"));
                nimbusOverrides.put(key, UIManager.put(key, accented));
            }
            String textKey = tab + state + "].textForeground";
            nimbusOverrides.put(textKey, UIManager.put(textKey, color(foreground)));
        }
    }

    private Painter<JComponent> nimbusSelectedTabPainter(AbstractRegionPainter basePainter, boolean pressed) {
        Color top = color(dark ? "#985011" : "#FFD49B");
        Color bottom = color(dark ? "#713509" : "#F2A348");
        Color outline = color(dark ? "#FFB454" : "#9A4100");
        return (graphics, component, width, height) -> {
            basePainter.paint(graphics, component, width, height);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setPaint(new GradientPaint(0, 2, pressed ? bottom : top, 0, height - 2, bottom));
                g.fillRoundRect(2, 2, width - 4, height - 4, 8, 8);
                g.setColor(outline);
                g.drawRoundRect(2, 2, width - 5, height - 5, 8, 8);
            } finally {
                g.dispose();
            }
        };
    }

    private void installNimbusDividerArrows(UIDefaults defaults, Map<String, Object> nimbusOverrides) {
        Color enabled = color(dark ? "#CFD5DE" : LIGHT_DIVIDER_ARROW);
        Color disabled = color(dark ? "#767F8B" : LIGHT_DISABLED_DIVIDER_ARROW);
        for (String state : new String[]{"Enabled", "Disabled"}) {
            String key = "ArrowButton[" + state + "].foregroundPainter";
            Object painter = defaults.get(key);
            if (painter instanceof AbstractRegionPainter) {
                Color glyph = "Enabled".equals(state) ? enabled : disabled;
                Painter<JComponent> arrow = nimbusDividerArrow((AbstractRegionPainter) painter, glyph);
                nimbusOverrides.put(key, UIManager.put(key, arrow));
            }
        }
    }

    private void installNimbusDividerGrip(Map<String, Object> nimbusOverrides) {
        Color gripOutline = color(dark ? "#737B86" : "#A7AFBA");
        Color gripFill = color(dark ? "#383E46" : "#E0E4E9");
        Painter<JComponent> grip = (graphics, component, width, height) -> {
            boolean vertical = ((JSplitPane) component).getOrientation() == JSplitPane.HORIZONTAL_SPLIT;
            int gripWidth = Math.min(width, vertical ? 4 : 18);
            int gripHeight = Math.min(height, vertical ? 18 : 4);
            int x = (width - gripWidth) / 2;
            int y = (height - gripHeight) / 2;
            graphics.setColor(gripOutline);
            graphics.fillRoundRect(x, y, gripWidth, gripHeight, 4, 4);
            graphics.setColor(gripFill);
            graphics.fillRoundRect(x + 1, y + 1, gripWidth - 2, gripHeight - 2, 2, 2);
        };
        for (String state : new String[]{"Enabled", "Enabled+Vertical"}) {
            String key = "SplitPane:SplitPaneDivider[" + state + "].foregroundPainter";
            nimbusOverrides.put(key, UIManager.put(key, grip));
        }
    }

    private static Painter<JComponent> nimbusDividerArrow(AbstractRegionPainter basePainter, Color color) {
        return (graphics, component, width, height) -> {
            String name = component.getName();
            if (!"SplitPaneDivider.leftOneTouchButton".equals(name) && !"SplitPaneDivider.rightOneTouchButton".equals(name)) {
                basePainter.paint(graphics, component, width, height);
                return;
            }

            // Nimbus expects a west-pointing glyph and rotates it for the other directions.
            int x = width / 2;
            int y = height / 2;
            int depth = Math.min(2, (width - 1) / 2);
            int span = Math.min(4, (height - 1) / 2);
            graphics.setColor(color);
            graphics.fillPolygon(new int[]{x - depth, x + depth, x + depth}, new int[]{y, y - span, y + span}, 3);
        };
    }

    private void installDividerArrows(UIDefaults defaults) {
        putColors(defaults, dark ? "#CFD5DE" : LIGHT_DIVIDER_ARROW, "SplitPane.arrowForeground");
        putColors(defaults, dark ? "#767F8B" : LIGHT_DISABLED_DIVIDER_ARROW, "SplitPane.disabledArrowForeground");
        String key = "SplitPaneDivider.border";
        defaults.put(key, new BorderUIResource.CompoundBorderUIResource(
                new ThemedDividerBorder(), defaults.getBorder(key)));
    }

    private static void putColors(UIDefaults defaults, String hex, String... keys) {
        ColorUIResource color = color(hex);
        for (String key : keys) {
            defaults.put(key, color);
        }
    }

    private static ColorUIResource color(String hex) {
        return new ColorUIResource(Color.decode(hex));
    }
}
