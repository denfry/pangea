package io.github.denfry.pangea.conformance;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Minecraft wire types: a reader over one packet body and a writer that builds one. */
final class Wire {

    private Wire() {
    }

    static final class In {
        private final byte[] data;
        private int pos;

        In(byte[] data) {
            this.data = data;
        }

        int remaining() {
            return data.length - pos;
        }

        int readByte() {
            if (pos >= data.length) {
                throw new IllegalStateException("packet ended early");
            }
            return data[pos++];
        }

        int readUnsignedByte() {
            return readByte() & 0xFF;
        }

        boolean readBoolean() {
            return readByte() != 0;
        }

        int readShort() {
            return (short) ((readUnsignedByte() << 8) | readUnsignedByte());
        }

        int readInt() {
            return (readUnsignedByte() << 24) | (readUnsignedByte() << 16) | (readUnsignedByte() << 8) | readUnsignedByte();
        }

        long readLong() {
            return ((long) readInt() << 32) | (readInt() & 0xFFFFFFFFL);
        }

        float readFloat() {
            return Float.intBitsToFloat(readInt());
        }

        double readDouble() {
            return Double.longBitsToDouble(readLong());
        }

        int readVarInt() {
            int value = 0;
            for (int shift = 0; shift < 35; shift += 7) {
                int b = readByte();
                value |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    return value;
                }
            }
            throw new IllegalStateException("VarInt too long");
        }

        byte[] readBytes(int length) {
            if (length < 0 || length > remaining()) {
                throw new IllegalStateException("bad length " + length);
            }
            byte[] out = new byte[length];
            System.arraycopy(data, pos, out, 0, length);
            pos += length;
            return out;
        }

        String readString() {
            return new String(readBytes(readVarInt()), StandardCharsets.UTF_8);
        }

        /** NBT strings use a two-byte length and modified UTF-8; plain text survives a UTF-8 decode. */
        String readShortString() {
            return new String(readBytes(readShort() & 0xFFFF), StandardCharsets.UTF_8);
        }

        byte[] rest() {
            return readBytes(remaining());
        }
    }

    static final class Out {
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        Out varInt(int value) {
            while ((value & ~0x7F) != 0) {
                bytes.write((value & 0x7F) | 0x80);
                value >>>= 7;
            }
            bytes.write(value);
            return this;
        }

        Out bool(boolean value) {
            bytes.write(value ? 1 : 0);
            return this;
        }

        Out u8(int value) {
            bytes.write(value);
            return this;
        }

        Out u16(int value) {
            bytes.write(value >>> 8);
            bytes.write(value);
            return this;
        }

        Out i32(int value) {
            bytes.write(value >>> 24);
            bytes.write(value >>> 16);
            bytes.write(value >>> 8);
            bytes.write(value);
            return this;
        }

        Out i64(long value) {
            i32((int) (value >>> 32));
            return i32((int) value);
        }

        Out f32(float value) {
            return i32(Float.floatToIntBits(value));
        }

        Out f64(double value) {
            return i64(Double.doubleToLongBits(value));
        }

        Out string(String value) {
            byte[] utf8 = value.getBytes(StandardCharsets.UTF_8);
            varInt(utf8.length);
            bytes.writeBytes(utf8);
            return this;
        }

        Out uuid(UUID id) {
            i64(id.getMostSignificantBits());
            return i64(id.getLeastSignificantBits());
        }

        Out raw(byte[] data) {
            bytes.writeBytes(data);
            return this;
        }

        byte[] toByteArray() {
            return bytes.toByteArray();
        }
    }
}
