package de.gedoplan.v5t11.leitstand.entity.fahrzeug;

import de.gedoplan.v5t11.util.jsonb.JsonbWithVisibility;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FahrzeugPositionTest {

  @Test
  void json_wird_gelesen() {
    String json = "{\"abstand\":1250,\"betriebsnummer\":\"BR 218 001\",\"gleisId\":\"G1@S1\",\"lastChangeMillis\":4711,\"rueckwaerts\":true,\"zaehlrichtung\":true}";

    FahrzeugPosition position = JsonbWithVisibility.SHORT.fromJson(json, FahrzeugPosition.class);

    assertEquals("BR 218 001", position.getBetriebsnummer());
    assertEquals("G1", position.getGleisId().getName());
    assertEquals("S1", position.getGleisId().getBereich());
    assertEquals(1250, position.getAbstand());
    assertEquals(4711L, position.getLastChangeMillis());
    assertTrue(position.isRueckwaerts());
    assertTrue(position.isZaehlrichtung());
  }

  @Test
  void json_ohne_gleis() {
    FahrzeugPosition position = JsonbWithVisibility.SHORT.fromJson("{\"betriebsnummer\":\"V1\",\"lastChangeMillis\":1}", FahrzeugPosition.class);

    assertNull(position.getGleisId());
  }

  @Test
  void fahrtrichtung() {
    FahrzeugPosition position = new FahrzeugPosition();

    position.setZaehlrichtung(true);
    position.setRueckwaerts(false);
    assertTrue(position.isInZaehlrichtungUnterwegs());

    position.setRueckwaerts(true);
    assertFalse(position.isInZaehlrichtungUnterwegs());

    position.setZaehlrichtung(false);
    assertTrue(position.isInZaehlrichtungUnterwegs());
  }

  @Test
  void betriebsnummer_wird_geteilt() {
    assertTeile("218", "001", "218 001");
    assertTeile("BR", "218 001", "BR 218 001");
    assertTeile("E10", "1309", "E10-1309");
    assertTeile("V100", "", "V100");
    assertTeile("A", "B", " A / B ");
    assertTeile("", "", null);
  }

  private static void assertTeile(String teil1, String teil2, String betriebsnummer) {
    FahrzeugPosition position = new FahrzeugPosition();
    position.setBetriebsnummer(betriebsnummer);
    assertEquals(teil1, position.getBetriebsnummerTeil1(), betriebsnummer);
    assertEquals(teil2, position.getBetriebsnummerTeil2(), betriebsnummer);
  }
}
