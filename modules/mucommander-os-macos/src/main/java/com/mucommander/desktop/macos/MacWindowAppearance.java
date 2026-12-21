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

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;

import com.sun.jna.Callback;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;

/** Applies a native appearance to the current process's AppKit windows. */
final class MacWindowAppearance {
    private static final Set<DispatchCallback> PENDING = ConcurrentHashMap.newKeySet();

    private MacWindowAppearance() {}

    static CompletionStage<Void> apply(String appearanceName) {
        var applied = new CompletableFuture<Void>();
        DispatchCallback task = ignored -> {
            try {
                AppKit.setAppearance(appearanceName);
                applied.complete(null);
            } catch (RuntimeException | LinkageError e) {
                applied.completeExceptionally(e);
            }
        };

        // JNA holds callbacks weakly. Keep this one alive until the main queue runs it.
        PENDING.add(task);
        applied.whenComplete((unused, failure) -> PENDING.remove(task));
        try {
            AppKit.dispatch(task);
        } catch (RuntimeException | LinkageError e) {
            applied.completeExceptionally(e);
        }
        return applied;
    }

    public interface DispatchCallback extends Callback {
        void run(Pointer context);
    }

    private static final class AppKit {
        private static final NativeLibrary SYSTEM = NativeLibrary.getInstance("/usr/lib/libSystem.B.dylib");
        private static final NativeLibrary OBJC = NativeLibrary.getInstance("/usr/lib/libobjc.A.dylib");
        private static final NativeLibrary APP_KIT = NativeLibrary.getInstance("AppKit");

        private static void dispatch(DispatchCallback task) {
            // dispatch_get_main_queue() is an inline C function returning this queue's address.
            Pointer mainQueue = SYSTEM.getGlobalVariableAddress("_dispatch_main_q");
            SYSTEM.getFunction("dispatch_async_f").invokeVoid(new Object[]{mainQueue, null, task});
        }

        private static void setAppearance(String appearanceName) {
            Pointer pool = OBJC.getFunction("objc_autoreleasePoolPush").invokePointer(new Object[0]);
            try {
                Pointer application = send("NSApplication", "sharedApplication");
                Pointer appearance = null;
                if (appearanceName != null) {
                    Pointer name = APP_KIT.getGlobalVariableAddress(appearanceName).getPointer(0);
                    appearance = send("NSAppearance", "appearanceNamed:", name);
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

        private static Pointer send(String className, String method, Pointer... arguments) {
            Pointer receiver = OBJC.getFunction("objc_getClass").invokePointer(new Object[]{className});
            var parameters = new Object[arguments.length + 2];
            parameters[0] = receiver;
            parameters[1] = selector(method);
            System.arraycopy(arguments, 0, parameters, 2, arguments.length);
            return OBJC.getFunction("objc_msgSend").invokePointer(parameters);
        }

        private static Pointer selector(String name) {
            return OBJC.getFunction("sel_registerName").invokePointer(new Object[]{name});
        }
    }
}
