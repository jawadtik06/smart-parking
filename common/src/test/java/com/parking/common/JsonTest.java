package com.parking.common;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests de l'analyseur et du serialiseur JSON minimal du module commun. */
class JsonTest {

    @Test
    void parseObjetSimpleEtAccesseursTypes() {
        Map<String, Object> m = Json.parseObject(
                "{\"type\":\"STATE\",\"totalPlaces\":40,\"rate\":0.5,\"flag\":true,\"rien\":null}");
        assertEquals("STATE", Json.getString(m, "type", "def"));
        assertEquals("def", Json.getString(m, "absent", "def"));
        assertEquals(40, Json.getInt(m, "totalPlaces", 0));
        assertEquals(7, Json.getInt(m, "absent", 7));
        assertEquals(0.5, Json.getDouble(m, "rate", 0d));
        assertEquals(true, Json.getBoolean(m, "flag", false));
        assertEquals(false, Json.getBoolean(m, "absent", false));
        assertNull(m.get("rien"));
    }

    @Test
    void parseAccordeDesNombresEnChaine() {
        Map<String, Object> m = Json.parseObject("{\"n\":\"12\"}");
        assertEquals(12, Json.getInt(m, "n", 0));
        assertEquals(5, Json.getInt(m, "n2", 5));
        assertEquals(4, Json.getDouble(m, "n3", 4d));
    }

    @Test
    void parseTableauxEtObjetsImbriques() {
        Object parsed = Json.parse("{\"a\":[1,\"deux\",{\"b\":null}],\"c\":{}}");
        Map<String, Object> m = (Map<String, Object>) parsed;
        List<Object> a = (List<Object>) m.get("a");
        assertEquals(3, a.size());
        assertEquals(1.0, a.get(0));
        assertEquals("deux", a.get(1));
        Map<String, Object> inner = (Map<String, Object>) a.get(2);
        assertNull(inner.get("b"));
        assertTrue(((Map<String, Object>) m.get("c")).isEmpty());
    }

    @Test
    void parseEchappementsEtUnicode() {
        Map<String, Object> m = Json.parseObject("{\"s\":\"l\\\"igne\\n2\\ttab\\\\slash\\u0041\"}");
        assertEquals("l\"igne\n2\ttab\\slashA", m.get("s"));
    }

    @Test
    void parseEspacesEtTableauVide() {
        assertEquals(0, ((List<?>) Json.parse("  [ ] ")).size());
        assertEquals(0, ((Map<?, ?>) Json.parse("{}")).size());
    }

    @Test
    void writeEchappeEtRoundTrip() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("quote", "a\"b");
        m.put("slash", "\\");
        m.put("ctrl", "x\ty");
        List<Object> l = new ArrayList<>();
        l.add(3);
        l.add(true);
        l.add(null);
        m.put("list", l);
        String json = Json.write(m);
        Map<String, Object> back = Json.parseObject(json);
        assertEquals("a\"b", back.get("quote"));
        assertEquals("\\", back.get("slash"));
        assertEquals("x\ty", back.get("ctrl"));
        List<?> backList = (List<?>) back.get("list");
        assertEquals(3.0, backList.get(0));
        assertEquals(Boolean.TRUE, backList.get(1));
        assertNull(backList.get(2));
    }

    @Test
    void writeValeursNullesEtBooleennes() {
        assertEquals("null", Json.write(null));
        assertEquals("true", Json.write(Boolean.TRUE));
        assertEquals("12.0", Json.write(Double.valueOf(12)));
    }

    @Test
    void refuseJsonMalforme() {
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"a\":1} reste"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("[1,]"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"a\" 1}"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse(""));
        assertThrows(IllegalArgumentException.class, () -> Json.parseObject("[1,2]"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"s\":\"\\q\"}"));
    }

    @Test
    void refuseTramesTronquees() {
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"a\":1"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"a\":"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("\"abc"));
    }
}
