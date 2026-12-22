package dev.missioncontrol;

import java.util.ArrayDeque;
import java.util.Deque;

/** One undo stack shared by every page. */
public final class History {
    private static final Deque<Runnable> STACK = new ArrayDeque<>();

    public static void push(Runnable undo) {
        STACK.push(undo);
        while (STACK.size() > 50) STACK.removeLast();
    }

    public static boolean isEmpty() { return STACK.isEmpty(); }

    public static void undo() {
        if (!STACK.isEmpty()) STACK.pop().run();
    }
}
