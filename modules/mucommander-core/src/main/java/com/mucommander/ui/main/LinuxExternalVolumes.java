/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minidev.json.JSONValue;

import com.mucommander.ui.main.ExternalVolumes.Volume;

/** Uses the UDisks2 system service so unmount and removal retain its authorization and busy checks. */
final class LinuxExternalVolumes {
    private static final String SERVICE = "org.freedesktop.UDisks2";
    private static final String ROOT = "/org/freedesktop/UDisks2";
    private static final String DRIVE = SERVICE + ".Drive";
    private static final String BLOCK = SERVICE + ".Block";
    private static final String FILESYSTEM = SERVICE + ".Filesystem";

    private LinuxExternalVolumes() {}

    static List<Volume> list() throws IOException, InterruptedException {
        return mountedVolumes(inventory());
    }

    private static Map<?, ?> inventory() throws IOException, InterruptedException {
        byte[] response = ExternalVolumes.run("busctl", "--system", "--json=short", "call", SERVICE, ROOT,
                "org.freedesktop.DBus.ObjectManager", "GetManagedObjects");
        return managedObjects(new String(response, StandardCharsets.UTF_8));
    }

    static Map<?, ?> managedObjects(String json) throws IOException {
        var response = dictionary(JSONValue.parse(json));
        if ("a{oa{sa{sv}}}".equals(response.get("type")) && response.get("data") instanceof List<?>) {
            var data = (List<?>) response.get("data");
            if (data.size() == 1 && data.get(0) instanceof Map<?, ?>)
                return (Map<?, ?>) data.get(0);
        }
        throw new IOException("Invalid UDisks2 inventory");
    }

    static List<Volume> mountedVolumes(Map<?, ?> inventory) {
        return mountedVolumes(inventory, new HashSet<>());
    }

    private static List<Volume> mountedVolumes(Map<?, ?> inventory, Set<String> blocked) {
        var volumes = new ArrayList<Volume>();
        for (var entry : inventory.entrySet()) {
            var interfaces = dictionary(entry.getValue());
            var block = dictionary(interfaces.get(BLOCK));
            String drive = driveOf(inventory, block);
            var properties = dictionary(dictionary(inventory.get(drive)).get(DRIVE));
            if (properties.isEmpty())
                continue;

            String group = groupOf(drive, properties);
            if (flag(block, "HintSystem") || flag(dictionary(interfaces.get(SERVICE + ".Swapspace")), "Active"))
                blocked.add(group);

            var mounts = property(dictionary(interfaces.get(FILESYSTEM)), "MountPoints");
            if (!(mounts instanceof List<?>))
                continue;
            var mountedPaths = new ArrayList<String>();
            for (var value : (List<?>) mounts) {
                String mount = byteString(value);
                if (mount.isBlank())
                    continue;
                if (mount.equals("/") || mount.equals("/boot") || mount.startsWith("/boot/")
                        || !isRemovable(properties) || flag(block, "HintIgnore")) {
                    blocked.add(group);
                    continue;
                }

                mountedPaths.add(mount);
            }
            if (!mountedPaths.isEmpty() && entry.getKey().toString().startsWith(ROOT + "/block_devices/")) {
                mountedPaths.sort(String::compareTo);
                String location = String.join(", ", mountedPaths);
                String label = string(block, "IdLabel");
                String identity = string(block, "IdUUID") + ":" + driveIdentity(properties);
                volumes.add(new Volume(label.isBlank() ? mountedPaths.get(0) : label, location,
                        entry.getKey().toString(), identity, group));
            }
        }
        volumes.removeIf(volume -> blocked.contains(volume.physicalDisk));
        return volumes;
    }

    static void eject(Volume volume, List<Volume> expected) throws IOException, InterruptedException {
        var inventory = inventory();
        var remaining = new HashSet<>(expected);
        String drive = driveOf(inventory, dictionary(dictionary(inventory.get(volume.device)).get(BLOCK)));
        var initialDrive = dictionary(dictionary(inventory.get(drive)).get(DRIVE));
        String identity = driveIdentity(initialDrive);
        var devices = new HashSet<String>();
        for (var entry : expected) {
            if (!devices.add(entry.device))
                continue;
            requireUnchanged(inventory, volume, remaining);
            call(entry.device, FILESYSTEM, "Unmount");
            remaining.removeIf(v -> v.device.equals(entry.device));
            inventory = inventory();
        }

        requireUnchanged(inventory, volume, remaining);
        var currentDrive = dictionary(dictionary(inventory.get(drive)).get(DRIVE));
        if (!isRemovable(currentDrive) || !identity.equals(driveIdentity(currentDrive))
                || !volume.physicalDisk.equals(groupOf(drive, currentDrive)))
            throw new IOException("External drive changed during unmount");

        call(drive, DRIVE, flag(currentDrive, "CanPowerOff") ? "PowerOff" : "Eject");
    }

    private static void requireUnchanged(Map<?, ?> inventory, Volume volume, Set<Volume> expected) throws IOException {
        Set<String> blocked = new HashSet<>();
        var current = ExternalVolumes.onSameDisk(volume, mountedVolumes(inventory, blocked));
        if (blocked.contains(volume.physicalDisk) || !new HashSet<>(current).equals(expected))
            throw new IOException("Mounted volumes changed during removal");
    }

    private static void call(String object, String iface, String method) throws IOException, InterruptedException {
        ExternalVolumes.run("busctl", "--system", "--allow-interactive-authorization=yes", "call", SERVICE,
                object, iface, method, "a{sv}", "0");
    }

    private static boolean isRemovable(Map<?, ?> drive) {
        return (flag(drive, "Removable") || "usb".equals(string(drive, "ConnectionBus")))
                && (flag(drive, "CanPowerOff") || flag(drive, "Ejectable"));
    }

    private static String driveOf(Map<?, ?> inventory, Map<?, ?> block) {
        var visited = new HashSet<String>();
        while (!block.isEmpty()) {
            String drive = string(block, "Drive");
            if (drive.startsWith(ROOT + "/drives/"))
                return drive;
            String backing = string(block, "CryptoBackingDevice");
            if (!backing.startsWith(ROOT + "/block_devices/") || !visited.add(backing))
                break;
            block = dictionary(dictionary(inventory.get(backing)).get(BLOCK));
        }
        return "";
    }

    private static String groupOf(String drive, Map<?, ?> properties) {
        String sibling = string(properties, "SiblingId");
        return sibling.isBlank() ? drive : "siblings:" + sibling;
    }

    private static String driveIdentity(Map<?, ?> properties) {
        return string(properties, "Id") + ":" + string(properties, "Serial") + ":"
                + property(properties, "TimeDetected") + ":" + property(properties, "TimeMediaDetected");
    }

    private static String byteString(Object value) {
        if (!(value instanceof List<?>))
            return "";
        var bytes = (List<?>) value;
        byte[] result = new byte[bytes.size()];
        for (int i = 0; i < result.length; i++) {
            if (!(bytes.get(i) instanceof Number))
                return "";
            result[i] = ((Number) bytes.get(i)).byteValue();
        }
        int end = 0;
        while (end < result.length && result[end] != 0)
            end++;
        return new String(result, 0, end, StandardCharsets.UTF_8);
    }

    private static Object property(Map<?, ?> properties, String name) {
        return dictionary(properties.get(name)).get("data");
    }

    private static String string(Map<?, ?> properties, String name) {
        var value = property(properties, name);
        return value instanceof String ? (String) value : "";
    }

    private static boolean flag(Map<?, ?> properties, String name) {
        return Boolean.TRUE.equals(property(properties, name));
    }

    private static Map<?, ?> dictionary(Object value) {
        return value instanceof Map<?, ?> ? (Map<?, ?>) value : Map.of();
    }
}
