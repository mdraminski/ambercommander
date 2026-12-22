/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.desktop.macos;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;

import com.sun.jna.Callback;
import com.sun.jna.Function;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;

/** Shared Objective-C calls and dispatch to the AppKit main queue. */
final class MacAppKit {
    private MacAppKit() {}

    private static final NativeLibrary SYSTEM = NativeLibrary.getInstance("/usr/lib/libSystem.B.dylib");
    static final NativeLibrary OBJC = NativeLibrary.getInstance("/usr/lib/libobjc.A.dylib");
    static final Function SEND = OBJC.getFunction("objc_msgSend");
    private static final Set<DispatchCallback> PENDING = ConcurrentHashMap.newKeySet();

    static CompletionStage<Void> dispatch(Runnable action) {
        var applied = new CompletableFuture<Void>();
        DispatchCallback task = ignored -> {
            try {
                action.run();
                applied.complete(null);
            } catch (RuntimeException | LinkageError e) {
                applied.completeExceptionally(e);
            }
        };

        // JNA holds callbacks weakly. Keep this one alive until the main queue runs it.
        PENDING.add(task);
        applied.whenComplete((unused, failure) -> PENDING.remove(task));
        try {
            enqueue(task);
        } catch (RuntimeException | LinkageError e) {
            applied.completeExceptionally(e);
        }
        return applied;
    }

    public interface DispatchCallback extends Callback {
        void run(Pointer context);
    }

    private static void enqueue(DispatchCallback task) {
        // dispatch_get_main_queue() is an inline C function returning this queue's address.
        Pointer mainQueue = SYSTEM.getGlobalVariableAddress("_dispatch_main_q");
        SYSTEM.getFunction("dispatch_async_f").invokeVoid(new Object[]{mainQueue, null, task});
    }

    static Pointer type(String name) {
        return OBJC.getFunction("objc_getClass").invokePointer(new Object[]{name});
    }

    static Pointer selector(String name) {
        return OBJC.getFunction("sel_registerName").invokePointer(new Object[]{name});
    }

    static Pointer send(Pointer receiver, String method, Object... args) {
        Object[] call = new Object[args.length + 2];
        call[0] = receiver;
        call[1] = selector(method);
        System.arraycopy(args, 0, call, 2, args.length);
        return SEND.invokePointer(call);
    }
}
