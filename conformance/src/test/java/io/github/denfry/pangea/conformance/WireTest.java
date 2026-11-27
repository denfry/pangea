package io.github.denfry.pangea.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class WireTest {

    @Test
    void varIntsRoundTrip() {
        int[] values = {0, 1, 127, 128, 25565, Integer.MAX_VALUE, -1, Integer.MIN_VALUE};
        Wire.Out out = new Wire.Out();
        for (int value : values) {
            out.varInt(value);
        }
        Wire.In in = new Wire.In(out.toByteArray());
        for (int value : values) {
            assertEquals(value, in.readVarInt());
        }
        assertEquals(0, in.remaining());
    }

    @Test
    void numbersAndStringsRoundTrip() {
        Wire.Out out = new Wire.Out().f64(-12.5).f32(90f).i64(Long.MIN_VALUE).string("héllo");
        Wire.In in = new Wire.In(out.toByteArray());
        assertEquals(-12.5, in.readDouble());
        assertEquals(90f, in.readFloat());
        assertEquals(Long.MIN_VALUE, in.readLong());
        assertEquals("héllo", in.readString());
    }

    @Test
    void componentWithExtraAndTranslationFlattens() {
        // {"text":"Home ", "extra":[{"translate":"x.y","with":["a"]}]} as network NBT.
        Wire.Out out = new Wire.Out().u8(10);
        nbtString(out, "text", "Home ");
        out.u8(9).raw(shortString("extra")).u8(10).i32(1);
        nbtString(out, "translate", "x.y");
        out.u8(9).raw(shortString("with")).u8(8).i32(1).raw(shortString("a"));
        out.u8(0); // end of the extra compound
        out.u8(0); // end of the root compound
        Object tag = Nbt.readAnyTag(new Wire.In(out.toByteArray()));
        assertEquals("Home x.y[a]", Nbt.plainText(tag));
    }

    @Test
    void bareStringComponentIsItsText() {
        Wire.Out out = new Wire.Out().u8(8).raw(shortString("Welcome home."));
        assertEquals("Welcome home.", Nbt.plainText(Nbt.readAnyTag(new Wire.In(out.toByteArray()))));
    }

    private static void nbtString(Wire.Out out, String name, String value) {
        out.u8(8).raw(shortString(name)).raw(shortString(value));
    }

    private static byte[] shortString(String value) {
        byte[] utf8 = value.getBytes(StandardCharsets.UTF_8);
        return new Wire.Out().u16(utf8.length).raw(utf8).toByteArray();
    }
}
