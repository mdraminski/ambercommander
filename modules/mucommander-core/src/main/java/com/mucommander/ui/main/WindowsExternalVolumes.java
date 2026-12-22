/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import net.minidev.json.JSONValue;

import com.mucommander.ui.main.ExternalVolumes.Volume;

/** Uses Windows Storage and Plug and Play to map partitions to a safe-removal target. */
final class WindowsExternalVolumes {
    private WindowsExternalVolumes() {}

    static List<Volume> list() throws IOException, InterruptedException {
        return parseInventory(new String(run(null), StandardCharsets.UTF_8));
    }

    static List<Volume> parseInventory(String json) throws IOException {
        var parsed = JSONValue.parse(json);
        if (!(parsed instanceof List<?>))
            throw new IOException("Invalid Windows disk inventory");

        var volumes = new ArrayList<Volume>();
        for (var entry : (List<?>) parsed) {
            if (!(entry instanceof Map<?, ?>))
                throw new IOException("Invalid Windows volume entry");
            var fields = (Map<?, ?>) entry;
            if (!(fields.get("paths") instanceof List<?>))
                throw new IOException("Missing Windows volume mount paths");
            var paths = (List<?>) fields.get("paths");
            if (paths.isEmpty() || paths.stream().anyMatch(path -> !(path instanceof String)))
                throw new IOException("Invalid Windows volume mount paths");

            String firstPath = (String) paths.get(0);
            String name = required(fields, "name");
            String location = paths.stream().map(Object::toString).collect(Collectors.joining(", "));
            String displayName = firstPath.equalsIgnoreCase(name + "\\") ? name
                    : name + " (" + (firstPath.length() == 3 ? firstPath.substring(0, 2) : firstPath) + ")";
            volumes.add(new Volume(displayName, location, required(fields, "device"),
                    required(fields, "uuid"), required(fields, "physicalDisk")));
        }
        return volumes;
    }

    private static String required(Map<?, ?> fields, String key) throws IOException {
        var value = fields.get(key);
        if (value instanceof String && !((String) value).isBlank())
            return (String) value;
        throw new IOException("Invalid Windows volume field " + key);
    }

    static void eject(String device) throws IOException, InterruptedException {
        run(Base64.getEncoder().encodeToString(device.getBytes(StandardCharsets.UTF_8)));
    }

    private static byte[] run(String deviceToken) throws IOException, InterruptedException {
        String systemRoot = System.getenv("SystemRoot");
        if (systemRoot == null)
            throw new IOException("Windows system directory is unavailable");

        try (var script = WindowsExternalVolumes.class.getResourceAsStream("/platform/windows/external-volumes.ps1")) {
            if (script == null)
                throw new IOException("Windows disk integration is missing");

            // Windows PowerShell expects UTF-16LE for -EncodedCommand. Pass the fixed script in memory.
            String command = new String(script.readAllBytes(), StandardCharsets.UTF_8);
            if (deviceToken != null)
                command = "& {\n" + command + "\n} -DeviceToken '" + deviceToken + "'";
            String encoded = Base64.getEncoder().encodeToString(command.getBytes(StandardCharsets.UTF_16LE));
            String powerShell = Path.of(systemRoot, "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toString();
            return ExternalVolumes.run(powerShell, "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded);
        }
    }
}
