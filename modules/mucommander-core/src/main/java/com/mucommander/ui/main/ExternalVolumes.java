/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import com.mucommander.commons.runtime.OsFamily;

final class ExternalVolumes {
    static final class Volume {
        final String name;
        final String mountPoint;
        final String device;
        final String uuid;
        final String physicalDisk;

        Volume(String name, String mountPoint, String device, String uuid, String physicalDisk) {
            this.name = name;
            this.mountPoint = mountPoint;
            this.device = device;
            this.uuid = uuid;
            this.physicalDisk = physicalDisk;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Volume))
                return false;
            var volume = (Volume) other;
            return name.equals(volume.name) && mountPoint.equals(volume.mountPoint) && device.equals(volume.device)
                    && uuid.equals(volume.uuid) && physicalDisk.equals(volume.physicalDisk);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, mountPoint, device, uuid, physicalDisk);
        }
    }

    private ExternalVolumes() {}

    static boolean supported() {
        return OsFamily.MAC_OS.isCurrent() || OsFamily.WINDOWS.isCurrent() || OsFamily.LINUX.isCurrent();
    }

    static List<Volume> list() throws IOException, InterruptedException {
        List<Volume> volumes;
        if (OsFamily.MAC_OS.isCurrent())
            volumes = MacExternalVolumes.list();
        else if (OsFamily.WINDOWS.isCurrent())
            volumes = WindowsExternalVolumes.list();
        else if (OsFamily.LINUX.isCurrent())
            volumes = LinuxExternalVolumes.list();
        else
            volumes = List.of();
        return volumes.stream()
                .sorted(Comparator.comparing((Volume v) -> v.name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(v -> v.mountPoint).thenComparing(v -> v.device))
                .collect(Collectors.toList());
    }

    static List<Volume> onSameDisk(Volume volume, List<Volume> volumes) {
        return volumes.stream().filter(v -> v.physicalDisk.equals(volume.physicalDisk)).collect(Collectors.toList());
    }

    static void eject(Volume volume, List<Volume> expected) throws IOException, InterruptedException {
        if (!expected.contains(volume) || !onSameDisk(volume, list()).equals(expected))
            throw new IOException("Mounted volumes changed since the menu was opened");

        if (OsFamily.MAC_OS.isCurrent())
            MacExternalVolumes.ejectDevice(volume.physicalDisk);
        else if (OsFamily.WINDOWS.isCurrent())
            WindowsExternalVolumes.eject(volume.physicalDisk);
        else if (OsFamily.LINUX.isCurrent())
            LinuxExternalVolumes.eject(volume, expected);
    }

    static byte[] run(String executable, String... args) throws IOException, InterruptedException {
        var directory = Files.createTempDirectory("amber-disk-");
        var output = directory.resolve("stdout");
        var error = directory.resolve("stderr");
        var command = new ArrayList<String>();
        command.add(executable);
        command.addAll(List.of(args));
        try {
            var process = new ProcessBuilder(command).redirectError(error.toFile()).redirectOutput(output.toFile()).start();
            try {
                if (!process.waitFor(45, TimeUnit.SECONDS))
                    throw new IOException("Disk operation timed out");
                if (process.exitValue() != 0) {
                    var message = Files.readString(error, StandardCharsets.UTF_8).strip();
                    if (message.isBlank())
                        message = Files.readString(output, StandardCharsets.UTF_8).strip();
                    throw new IOException(message.isBlank() ? "Disk operation failed" : message);
                }
                return Files.readAllBytes(output);
            } finally {
                if (process.isAlive()) {
                    process.destroyForcibly();
                    process.waitFor(5, TimeUnit.SECONDS);
                }
            }
        } finally {
            Files.deleteIfExists(output);
            Files.deleteIfExists(error);
            Files.deleteIfExists(directory);
        }
    }
}
