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
}
