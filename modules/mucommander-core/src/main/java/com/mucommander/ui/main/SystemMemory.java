/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.main;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mucommander.commons.runtime.OsFamily;
import com.sun.management.OperatingSystemMXBean;

/** Physical memory available to applications, including reclaimable cache. */
final class SystemMemory {
    private static final Logger LOGGER = LoggerFactory.getLogger(SystemMemory.class);
    private static final long CACHE_NANOS = TimeUnit.SECONDS.toNanos(4);
    private static final Pattern LINUX_FIELDS = Pattern.compile("(?m)^(MemTotal|MemAvailable):[ \t]+(\\d+)[ \t]+kB");
    private static final Pattern MAC_PAGE_SIZE = Pattern.compile("page size of (\\d+) bytes");
    private static final Pattern MAC_FIELDS = Pattern.compile(
            "(?m)^(Anonymous pages|Pages purgeable|Pages wired down|Pages occupied by compressor):[ \t]+(\\d+)\\.");

    private static long sampledAt;
    private static SystemMemory cached;
    private static boolean sampled;
    final long total;
    final long available;

    private SystemMemory(long total, long available) {
        this.total = total;
        this.available = available;
    }

    /** Call on a worker thread. Cache the sample across status bars in different windows. */
    static synchronized SystemMemory sample() {
        if (!sampled || System.nanoTime() - sampledAt >= CACHE_NANOS) {
            cached = read();
            sampledAt = System.nanoTime();
            sampled = true;
        }
        return cached;
    }

    private static SystemMemory read() {
        try {
            if (OsFamily.LINUX.isCurrent()) {
                return parseLinux(Files.readString(Path.of("/proc/meminfo")));
            }
            var bean = ManagementFactory.getOperatingSystemMXBean();
            if (bean instanceof OperatingSystemMXBean) {
                var os = (OperatingSystemMXBean) bean;
                // Use the names available in the Java 11 API used to compile this module.
                long total = os.getTotalPhysicalMemorySize();
                if (OsFamily.MAC_OS.isCurrent()) {
                    return readMac(total);
                }
                if (OsFamily.WINDOWS.isCurrent()) {
                    return checked(total, os.getFreePhysicalMemorySize());
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException | LinkageError e) {
            LOGGER.debug("Could not read system memory statistics", e);
        }
        return null;
    }

    static SystemMemory parseLinux(String meminfo) {
        var fields = readFields(LINUX_FIELDS, meminfo);
        long total = fields.getOrDefault("MemTotal", -1L);
        long available = fields.getOrDefault("MemAvailable", -1L);
        return checked(Math.multiplyExact(total, 1024), Math.multiplyExact(available, 1024));
    }

    private static SystemMemory readMac(long total) throws IOException, InterruptedException {
        var process = new ProcessBuilder("/usr/bin/vm_stat").redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try (var output = process.getInputStream()) {
            if (!process.waitFor(2, TimeUnit.SECONDS) || process.exitValue() != 0) {
                return null;
            }
            return parseMac(total, new String(output.readAllBytes(), StandardCharsets.US_ASCII));
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    static SystemMemory parseMac(long total, String stats) {
        var pageSize = MAC_PAGE_SIZE.matcher(stats);
        var fields = readFields(MAC_FIELDS, stats);
        if (!pageSize.find() || fields.size() != 4) {
            return null;
        }
        // Anonymous pages excluding purgeable pages, plus wired and compressed memory.
        // File caches can be reclaimed, so counting only free pages understates availability.
        long appPages = Math.max(0, fields.get("Anonymous pages") - fields.get("Pages purgeable"));
        long usedPages = appPages + fields.get("Pages wired down") + fields.get("Pages occupied by compressor");
        long used = Math.multiplyExact(usedPages, Long.parseLong(pageSize.group(1)));
        return checked(total, Math.max(0, total - used));
    }

    private static Map<String, Long> readFields(Pattern pattern, String input) {
        var fields = new HashMap<String, Long>();
        var match = pattern.matcher(input);
        while (match.find()) {
            fields.put(match.group(1), Long.parseLong(match.group(2)));
        }
        return fields;
    }

    private static SystemMemory checked(long total, long available) {
        return total > 0 && available >= 0 && available <= total ? new SystemMemory(total, available) : null;
    }
}
