package io.github.denfry.pangea.conformance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads network NBT (a type byte followed by an unnamed payload) into plain Java values and turns
 * text components into plain text. Only what the harness needs to compare chat messages.
 */
final class Nbt {

    private Nbt() {
    }

    /** Reads one unnamed tag as sent on the network. */
    static Object readAnyTag(Wire.In in) {
        return readPayload(in, in.readUnsignedByte(), 0);
    }

    private static Object readPayload(Wire.In in, int type, int depth) {
        if (depth > 64) {
            throw new IllegalStateException("NBT nested too deep");
        }
        return switch (type) {
            case 0 -> null;
            case 1 -> (byte) in.readByte();
            case 2 -> (short) in.readShort();
            case 3 -> in.readInt();
            case 4 -> in.readLong();
            case 5 -> in.readFloat();
            case 6 -> in.readDouble();
            case 7 -> in.readBytes(in.readInt());
            case 8 -> in.readShortString();
            case 9 -> {
                int elementType = in.readUnsignedByte();
                int size = in.readInt();
                List<Object> list = new ArrayList<>(Math.max(0, Math.min(size, 1024)));
                for (int i = 0; i < size; i++) {
                    list.add(readPayload(in, elementType, depth + 1));
                }
                yield list;
            }
            case 10 -> {
                Map<String, Object> map = new LinkedHashMap<>();
                for (int tag = in.readUnsignedByte(); tag != 0; tag = in.readUnsignedByte()) {
                    String name = in.readShortString();
                    map.put(name, readPayload(in, tag, depth + 1));
                }
                yield map;
            }
            case 11 -> {
                int size = in.readInt();
                int[] values = new int[size];
                for (int i = 0; i < size; i++) {
                    values[i] = in.readInt();
                }
                yield values;
            }
            case 12 -> {
                int size = in.readInt();
                long[] values = new long[size];
                for (int i = 0; i < size; i++) {
                    values[i] = in.readLong();
                }
                yield values;
            }
            default -> throw new IllegalStateException("unknown NBT tag type " + type);
        };
    }

    /**
     * Flattens a text component to plain text. A translatable component without a local language
     * file renders as its key followed by its arguments in brackets, which is enough to tell
     * vanilla errors apart.
     */
    static String plainText(Object component) {
        StringBuilder out = new StringBuilder();
        appendText(component, out);
        return out.toString();
    }

    private static void appendText(Object component, StringBuilder out) {
        if (component instanceof String text) {
            out.append(text);
        } else if (component instanceof List<?> list) {
            list.forEach(child -> appendText(child, out));
        } else if (component instanceof Map<?, ?> map) {
            Object text = map.get("text");
            if (text == null) {
                text = map.get("");
            }
            if (text instanceof String s) {
                out.append(s);
            }
            if (map.get("translate") instanceof String key) {
                out.append(key);
                if (map.get("with") instanceof List<?> args && !args.isEmpty()) {
                    out.append('[');
                    for (int i = 0; i < args.size(); i++) {
                        if (i > 0) {
                            out.append(", ");
                        }
                        appendText(args.get(i), out);
                    }
                    out.append(']');
                }
            }
            if (map.get("extra") instanceof List<?> extra) {
                extra.forEach(child -> appendText(child, out));
            }
        } else if (component != null) {
            out.append(component);
        }
    }
}
