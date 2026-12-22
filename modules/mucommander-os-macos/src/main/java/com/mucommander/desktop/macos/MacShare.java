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

import java.awt.AWTEvent;
import java.awt.EventQueue;
import java.awt.Frame;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.MouseInfo;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import javax.swing.SwingUtilities;

import com.sun.jna.Callback;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;

import static com.mucommander.desktop.macos.MacAppKit.*;

/** Presents the system sharing picker. Only AppKit's main queue touches the picker and delegate. */
final class MacShare {
    private MacShare() {}

    @Structure.FieldOrder({"x", "y", "width", "height"})
    public static final class Rect extends Structure implements Structure.ByValue {
        public double x, y, width = 1, height = 1;
    }

    public interface Choice extends Callback {
        void invoke(Pointer self, Pointer selector, Pointer picker, Pointer service);
    }

    // The delegate is weak and the Objective-C runtime does not retain JNA callbacks.
    private static final Choice CHOICE = MacShare::finish;
    private static Pointer delegate;
    private static Pointer picker;
    private static CompletableFuture<Boolean> pending;

    static CompletionStage<Boolean> show(Frame parent, List<File> files) {
        // A popup can have its own window, so Frame.getMousePosition() may be null.
        // Capture the release point before Swing dismisses the menu or the pointer moves.
        var event = EventQueue.getCurrentEvent();
        var mouse = event instanceof MouseEvent ? ((MouseEvent) event).getLocationOnScreen()
                : MouseInfo.getPointerInfo().getLocation();
        SwingUtilities.convertPointFromScreen(mouse, parent);
        var result = new CompletableFuture<Boolean>();
        EventQueue.invokeLater(() -> {
            if (!parent.isActive()) {
                result.complete(false);
                return;
            }
            int top = parent.getInsets().top;
            int height = parent.getHeight() - top;
            int x = Math.max(0, Math.min(mouse.x, parent.getWidth() - 1));
            int y = Math.max(0, Math.min(mouse.y - top, height - 1));
            if (supportsClose())
                listenForDismissal(parent, result);
            dispatch(() -> present(files, x, y, height, result)).whenComplete((unused, failure) -> {
                if (failure != null)
                    result.completeExceptionally(failure);
            });
        });
        return result;
    }

    // Swing sometimes receives the dismissal event instead of the native popover.
    private static void listenForDismissal(Frame parent, CompletableFuture<Boolean> result) {
        var keyboard = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        KeyEventDispatcher escape = event -> {
            if (event.getID() != KeyEvent.KEY_PRESSED || event.getKeyCode() != KeyEvent.VK_ESCAPE
                    || !parent.isActive() || result.isDone())
                return false;
            close(result);
            return true;
        };
        AWTEventListener outside = event -> {
            if (event.getID() == MouseEvent.MOUSE_PRESSED && !result.isDone()
                    && SwingUtilities.getWindowAncestor(((MouseEvent) event).getComponent()) == parent)
                close(result);
        };
        keyboard.addKeyEventDispatcher(escape);
        Toolkit.getDefaultToolkit().addAWTEventListener(outside, AWTEvent.MOUSE_EVENT_MASK);
        result.whenComplete((chosen, error) -> EventQueue.invokeLater(() -> {
            keyboard.removeKeyEventDispatcher(escape);
            Toolkit.getDefaultToolkit().removeAWTEventListener(outside);
        }));
    }

    private static void close(CompletableFuture<Boolean> result) {
        dispatch(() -> {
            if (pending == result)
                SEND.invokeVoid(new Object[]{picker, selector("close")});
        });
    }

    // NSSharingServicePicker.close was introduced in macOS 13.
    private static boolean supportsClose() {
        return OBJC.getFunction("class_getInstanceMethod").invokePointer(
                new Object[]{type("NSSharingServicePicker"), selector("close")}) != null;
    }

    private static void present(List<File> files, int x, int y, int height, CompletableFuture<Boolean> result) {
        if (picker != null || files.isEmpty()) {
            result.complete(false);
            return;
        }
        Pointer app = send(type("NSApplication"), "sharedApplication");
        Pointer view = send(send(app, "mainWindow"), "contentView");
        // The user can switch apps between the Swing action and this main-queue callback.
        if (view == null || SEND.invokeInt(new Object[]{app, selector("isActive")}) == 0) {
            result.complete(false);
            return;
        }
        if (delegate == null)
            delegate = createDelegate();
        Pointer urls = send(type("NSMutableArray"), "arrayWithCapacity:", (long) files.size());
        for (File file : files) {
            Pointer path = send(type("NSString"), "stringWithUTF8String:", file.getAbsolutePath());
            Pointer url = send(type("NSURL"), "fileURLWithPath:", path);
            if (url == null)
                throw new IllegalArgumentException("Invalid file URL");
            SEND.invokeVoid(new Object[]{urls, selector("addObject:"), url});
        }
        var anchor = new Rect();
        anchor.x = x;
        anchor.y = SEND.invokeInt(new Object[]{view, selector("isFlipped")}) != 0 ? y : height - y;
        picker = send(send(type("NSSharingServicePicker"), "alloc"), "initWithItems:", urls);
        if (picker == null)
            throw new IllegalStateException("Sharing picker unavailable");
        pending = result;
        try {
            SEND.invokeVoid(new Object[]{picker, selector("setDelegate:"), delegate});
            SEND.invokeVoid(new Object[]{picker, selector("showRelativeToRect:ofView:preferredEdge:"), anchor, view, 1L});
        } catch (RuntimeException | LinkageError failure) {
            result.completeExceptionally(failure);
            if (pending == result)
                finish(null, null, picker, null);
        }
    }

    private static Pointer createDelegate() {
        Pointer cls = OBJC.getFunction("objc_allocateClassPair").invokePointer(
                new Object[]{type("NSObject"), "AmberCommanderSharingDelegate", 0L});
        if (cls == null || OBJC.getFunction("class_addMethod").invokeInt(new Object[]{cls,
                selector("sharingServicePicker:didChooseSharingService:"), CHOICE, "v@:@@"}) == 0)
            throw new IllegalStateException("Cannot register sharing delegate");
        OBJC.getFunction("objc_registerClassPair").invokeVoid(new Object[]{cls});
        return send(cls, "new");
    }

    private static void finish(Pointer self, Pointer method, Pointer sender, Pointer service) {
        if (!sender.equals(picker))
            return;
        // A nil service indicates cancellation. Release after the delegate call returns.
        var result = pending;
        send(picker, "autorelease");
        pending = null;
        picker = null;
        result.complete(service != null);
    }
}
