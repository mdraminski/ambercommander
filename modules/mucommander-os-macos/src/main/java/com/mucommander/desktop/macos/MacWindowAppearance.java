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
