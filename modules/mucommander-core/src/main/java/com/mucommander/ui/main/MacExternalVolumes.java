/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import com.mucommander.ui.main.ExternalVolumes.Volume;

import org.w3c.dom.Element;
import org.xml.sax.SAXException;

/** Discovers mounted volumes backed by external physical media and ejects their devices. */
final class MacExternalVolumes {
    private MacExternalVolumes() {}

    static List<Volume> list() throws IOException, InterruptedException {
        var external = disks(run("list", "-plist", "external", "physical"));
        if (external.isEmpty())
            return List.of();

        return mountedVolumes(external, disks(run("list", "-plist")));
    }

    static void ejectDevice(String device) throws IOException, InterruptedException {
        if (!device.matches("disk[0-9]+"))
            throw new IOException("Invalid whole disk identifier");
        run("eject", device);
    }

    static List<Volume> mountedVolumes(List<Element> externalDisks, List<Element> allDisks) {
        Map<String, String> physicalStores = new HashMap<>();
        Map<String, List<Volume>> byDisk = new HashMap<>();
        for (var disk : externalDisks) {
            String id = value(disk, "DeviceIdentifier");
            if (!id.matches("disk[0-9]+"))
                continue;
            physicalStores.put(id, id);
            var partitions = elements(field(disk, "Partitions"));
            for (var partition : partitions)
                physicalStores.put(value(partition, "DeviceIdentifier"), id);

            var volumes = byDisk.computeIfAbsent(id, key -> new ArrayList<>());
            addMountedVolume(disk, id, volumes);
            for (var partition : partitions)
                addMountedVolume(partition, id, volumes);
        }
        Set<String> blockedDisks = new HashSet<>();
        for (var disk : allDisks) {
            var stores = elements(field(disk, "APFSPhysicalStores"));
            // A container spanning multiple devices cannot be safely represented as one eject target.
            if (stores.size() != 1) {
                for (var store : stores)
                    blockedDisks.add(physicalStores.get(value(store, "DeviceIdentifier")));
                continue;
            }
            String id = physicalStores.get(value(stores.get(0), "DeviceIdentifier"));
            if (id != null)
                for (var volume : elements(field(disk, "APFSVolumes")))
                    addMountedVolume(volume, id, byDisk.get(id));
        }
        return byDisk.entrySet().stream()
                .filter(entry -> !blockedDisks.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .filter(volumes -> volumes.stream().noneMatch(volume ->
                        volume.mountPoint.equals("/") || volume.mountPoint.startsWith("/System/Volumes/")))
                .flatMap(List::stream)
                .sorted(Comparator.comparing((Volume volume) -> volume.name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(volume -> volume.mountPoint))
                .collect(Collectors.toList());
    }

    private static void addMountedVolume(Element entry, String disk, List<Volume> volumes) {
        String mountPoint = value(entry, "MountPoint");
        String device = value(entry, "DeviceIdentifier");
        if (!mountPoint.startsWith("/") || !device.matches("disk[0-9]+(?:s[0-9]+)*"))
            return;

        String name = value(entry, "VolumeName");
        String uuid = value(entry, "VolumeUUID");
        volumes.add(new Volume(name.isBlank() ? mountPoint : name, mountPoint, device,
                uuid.isBlank() ? value(entry, "DiskUUID") : uuid, disk));
    }

    static List<Element> disks(byte[] plist) throws IOException {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            var document = factory.newDocumentBuilder().parse(new ByteArrayInputStream(plist));
            var root = elements(document.getDocumentElement());
            if (root.size() != 1 || field(root.get(0), "AllDisksAndPartitions") == null)
                throw new IOException("Missing disk list in diskutil output");
            return elements(field(root.get(0), "AllDisksAndPartitions"));
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("Could not read diskutil property list", e);
        }
    }

    private static String value(Element dictionary, String key) {
        var entry = field(dictionary, key);
        return entry == null ? "" : entry.getTextContent();
    }

    private static Element field(Element dictionary, String key) {
        var entries = elements(dictionary);
        for (int i = 0; i + 1 < entries.size(); i += 2)
            if (entries.get(i).getTextContent().equals(key))
                return entries.get(i + 1);
        return null;
    }

    private static List<Element> elements(Element parent) {
        var result = new ArrayList<Element>();
        if (parent != null)
            for (var node = parent.getFirstChild(); node != null; node = node.getNextSibling())
                if (node instanceof Element)
                    result.add((Element) node);
        return result;
    }

    private static byte[] run(String... args) throws IOException, InterruptedException {
        return ExternalVolumes.run("/usr/sbin/diskutil", args);
    }
}
