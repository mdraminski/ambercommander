/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Based on the trolCommander file comparison feature by Oleg Trifonov and contributors.
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.action.impl;

import com.mucommander.commons.file.AbstractFile;
import com.mucommander.commons.file.protocol.local.LocalFile;
import com.mucommander.conf.MuConfigurations;
import com.mucommander.conf.MuPreference;
import com.mucommander.desktop.ActionType;
import com.mucommander.process.ProcessRunner;
import com.mucommander.translator.Translator;
import com.mucommander.ui.action.AbstractActionDescriptor;
import com.mucommander.ui.action.ActionCategory;
import com.mucommander.ui.action.MuAction;
import com.mucommander.ui.dialog.InformationDialog;
import com.mucommander.ui.dialog.pref.general.GeneralPreferencesDialog;
import com.mucommander.ui.main.FolderPanel;
import com.mucommander.ui.main.MainFrame;

import javax.swing.SwingUtilities;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Map;
import java.util.regex.Pattern;

/** Opens the two highlighted files in a configured external diff tool. */
public class CompareFilesAction extends MuAction {
    private static final Pattern ARGUMENT = Pattern.compile("\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"']+))(?=\\s|$)");

    public CompareFilesAction(MainFrame mainFrame, Map<String, Object> properties) {
        super(mainFrame, properties);
    }

    @Override
    public void performAction() {
        File left = selectedLocalFile(mainFrame.getLeftPanel());
        File right = selectedLocalFile(mainFrame.getRightPanel());
        if (mainFrame.isSinglePanel() || mainFrame.isOppositePanePreviewVisible() || left == null || right == null) {
            InformationDialog.showErrorDialog(mainFrame.getJFrame(), Translator.get("compare_files.select_two"));
            return;
        }

        var preferences = MuConfigurations.getPreferences();
        String tool = preferences.getVariable(MuPreference.DIFF_TOOL, "").strip();
        if (tool.isEmpty()) {
            var dialog = GeneralPreferencesDialog.getDialog();
            dialog.setActiveTab(GeneralPreferencesDialog.MISC_TAB);
            dialog.showDialog();
            return;
        }

        String[] command;
        try {
            command = buildCommand(tool, preferences.getVariable(MuPreference.DIFF_TOOL_ARGUMENTS, ""), left, right);
        } catch (IllegalArgumentException ex) {
            InformationDialog.showErrorDialog(mainFrame.getJFrame(), Translator.get("compare_files.invalid_arguments"));
            return;
        }

        try {
            ProcessRunner.executeAsync(command, null).thenAccept(output ->
                    output.filter(message -> !message.isBlank()).ifPresent(message ->
                            SwingUtilities.invokeLater(() -> InformationDialog.showErrorDialog(mainFrame.getJFrame(), message))));
        } catch (IOException ex) {
            InformationDialog.showErrorDialog(mainFrame.getJFrame(), getDescriptor().getLabel(),
                    Translator.get("compare_files.launch_failed"), null, ex);
        }
    }

    private static File selectedLocalFile(FolderPanel panel) {
        AbstractFile file = panel.getFileTable().getSelectedFile(false, true);
        if (file == null || !LocalFile.SCHEMA.equals(file.getURL().getScheme()) || file.isDirectory()) {
            return null;
        }
        Object localFile = file.getUnderlyingFileObject();
        return localFile instanceof File ? (File) localFile : null;
    }

    private static String[] buildCommand(String tool, String arguments, File left, File right) {
        var command = new ArrayList<String>();
        command.add(tool);
        String options = arguments.strip();
        var matcher = ARGUMENT.matcher(options);
        for (int position = 0; position < options.length(); position = matcher.end()) {
            matcher.region(position, options.length());
            if (!matcher.lookingAt()) {
                throw new IllegalArgumentException("Invalid diff arguments");
            }
            for (int group = 1; group <= matcher.groupCount(); group++) {
                String argument = matcher.group(group);
                if (argument != null) {
                    command.add(argument);
                    break;
                }
            }
        }
        command.add(left.getAbsolutePath());
        command.add(right.getAbsolutePath());
        return command.toArray(String[]::new);
    }

    @Override
    public Descriptor getDescriptor() {
        return new Descriptor();
    }

    public static class Descriptor extends AbstractActionDescriptor {
        @Override
        public String getId() {
            return ActionType.CompareFiles.getId();
        }

        @Override
        public ActionCategory getCategory() {
            return ActionCategory.FILES;
        }
    }
}
