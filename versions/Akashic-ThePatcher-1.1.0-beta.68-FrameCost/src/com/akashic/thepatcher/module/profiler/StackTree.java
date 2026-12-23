package com.akashic.thepatcher.module.profiler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The stacks seen by the sampler, joined from the outermost call. Written by the sampler thread only. */
final class StackTree {

    static final class Node {
        final Node parent;
        /** Internal class name and method, as "package.Class.method". */
        final String type;
        final String method;
        final int depth;
        final Map<String, Node> children = new HashMap<String, Node>(4);
        int self;
        int total;

        Node(Node parent, String type, String method) {
            this.parent = parent;
            this.type = type;
            this.method = method;
            depth = parent == null ? 0 : parent.depth + 1;
        }

        String name() {
            return type.substring(type.lastIndexOf('.') + 1) + "." + method;
        }

        List<Node> sorted() {
            final List<Node> list = new ArrayList<Node>(children.values());
            Collections.sort(list, BY_TOTAL);
            return list;
        }
    }

    static final Comparator<Node> BY_TOTAL = new Comparator<Node>() {
        @Override
        public int compare(Node a, Node b) {
            return b.total != a.total ? Integer.compare(b.total, a.total) : a.name().compareTo(b.name());
        }
    };

    final Node root = new Node(null, "", "");

    /** @param stack innermost call first, as Java gives it */
    Node add(StackTraceElement[] stack) {
        Node node = root;
        node.total++;
        for (int i = stack.length - 1; i >= 0; i--) {
            final String type = stack[i].getClassName();
            final String method = stack[i].getMethodName();
            final String key = type + '.' + method;
            Node next = node.children.get(key);
            if (next == null) {
                next = new Node(node, type, method);
                node.children.put(key, next);
            }
            next.total++;
            node = next;
        }
        node.self++;
        return node;
    }

    /** One line per stack, outermost call first and the count at the end: the format flame graph tools read. */
    static void collapsed(Node node, String before, StringBuilder out) {
        final String here = node.parent == null ? before : before + ";" + node.type.replace('.', '/') + "." + node.method;
        if (node.self > 0) out.append(here).append(' ').append(node.self).append('\n');
        for (Node child : node.children.values()) collapsed(child, here, out);
    }
}
