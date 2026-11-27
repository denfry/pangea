package io.github.denfry.pangea.runtime.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.denfry.pangea.api.data.DataType;
import io.github.denfry.pangea.api.world.Location;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DataCodecTest {

    @Test
    void roundTripsNestedValuesAndKeepsMapOrder() {
        Map<String, Location> homes = new LinkedHashMap<>();
        homes.put("zeta", new Location("minecraft:overworld", 1.5, 64, -3.25, 90f, 10f));
        homes.put("alpha", new Location("minecraft:the_nether", -8, 32, 0, 0f, 0f));
        DataType<Map<String, Location>> type = DataType.mapOf(DataType.location());

        String encoded = DataCodec.encode(type, homes);
        Map<String, Location> decoded = DataCodec.decode(type, encoded);

        assertEquals(homes, decoded);
        assertEquals(List.of("zeta", "alpha"), List.copyOf(decoded.keySet()));
    }

    @Test
    void roundTripsScalarsAndLists() {
        assertEquals(42, DataCodec.decode(DataType.integer(), DataCodec.encode(DataType.integer(), 42)));
        assertEquals(Long.MAX_VALUE, DataCodec.decode(DataType.longInteger(),
                DataCodec.encode(DataType.longInteger(), Long.MAX_VALUE)));
        assertEquals(true, DataCodec.decode(DataType.bool(), DataCodec.encode(DataType.bool(), true)));
        List<String> names = List.of("a", "b \"quoted\"");
        DataType<List<String>> listType = DataType.listOf(DataType.string());
        assertEquals(names, DataCodec.decode(listType, DataCodec.encode(listType, names)));
    }

    @Test
    void reportsShapeMismatchesAsIllegalState() {
        String text = DataCodec.encode(DataType.string(), "not a number");
        assertThrows(IllegalStateException.class, () -> DataCodec.decode(DataType.integer(), text));
        assertThrows(IllegalStateException.class, () -> DataCodec.decode(DataType.location(), "{\"world\":\"minecraft:a\"}"));
        assertThrows(IllegalStateException.class, () -> DataCodec.decode(DataType.integer(), "9999999999"));
        assertThrows(IllegalStateException.class, () -> DataCodec.decode(DataType.bool(), "1"));
    }

    @Test
    void refusesValuesItCannotStoreFaithfully() {
        assertThrows(IllegalArgumentException.class, () -> DataCodec.encode(DataType.decimal(), Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> DataCodec.encode(DataType.string(), null));
    }
}
