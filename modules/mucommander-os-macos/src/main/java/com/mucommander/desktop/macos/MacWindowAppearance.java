/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Based on the window appearance proposal in muCommander PR #1457.
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.desktop.macos;

import java.util.concurrent.CompletionStage;

import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;

import static com.mucommander.desktop.macos.MacAppKit.*;

/** Applies a native appearance to the current process's AppKit windows. */
final class MacWindowAppearance {
    private MacWindowAppearance() {}

    static CompletionStage<Void> apply(String appearanceName) {
        return dispatch(() -> setAppearance(appearanceName));
    }

    private static final NativeLibrary APP_KIT = NativeLibrary.getInstance("AppKit");

    private static void setAppearance(String appearanceName) {
        Pointer pool = OBJC.getFunction("objc_autoreleasePoolPush").invokePointer(new Object[0]);
        try {
            Pointer application = send(type("NSApplication"), "sharedApplication");
            Pointer appearance = null;
            if (appearanceName != null) {
                Pointer name = APP_KIT.getGlobalVariableAddress(appearanceName).getPointer(0);
                appearance = send(type("NSAppearance"), "appearanceNamed:", name);
                if (appearance == null) {
                    throw new IllegalStateException("AppKit appearance is unavailable: " + appearanceName);
                }
            }
            // A nil override lets AppKit follow the system appearance again.
            OBJC.getFunction("objc_msgSend").invokeVoid(new Object[]{application, selector("setAppearance:"), appearance});
        } finally {
            OBJC.getFunction("objc_autoreleasePoolPop").invokeVoid(new Object[]{pool});
        }
    }
}
