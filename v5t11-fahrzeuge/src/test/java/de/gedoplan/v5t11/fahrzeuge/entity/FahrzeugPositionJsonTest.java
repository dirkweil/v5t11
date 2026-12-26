package de.gedoplan.v5t11.fahrzeuge.entity;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import de.gedoplan.v5t11.util.jsonb.JsonbWithVisibility;

import java.io.StringReader;
import java.util.Set;

import jakarta.json.Json;
import jakarta.json.JsonObject;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FahrzeugPositionJsonTest {

  @Test
  void json_enthaelt_nur_die_veroeffentlichten_attribute() {
    FahrzeugPosition position = new FahrzeugPosition("BR 218 001");
    position.setGleisId(new BereichselementId("S1", "G1"));
    position.setAbstand(1250);
    position.setZaehlrichtung(false);
    position.setFahrstufe(5);
    position.setRueckwaerts(true);
    position.setLastChangeMillis(4711L);
    position.setBewegungAbMillis(99L);

    JsonObject json = Json.createReader(new StringReader(JsonbWithVisibility.SHORT.toJson(position))).readObject();

    assertEquals(Set.of("betriebsnummer", "gleisId", "abstand", "zaehlrichtung", "rueckwaerts", "lastChangeMillis"), json.keySet());
    assertEquals("BR 218 001", json.getString("betriebsnummer"));
    assertEquals(1250, json.getInt("abstand"));
    assertEquals(false, json.getBoolean("zaehlrichtung"));
    assertEquals(true, json.getBoolean("rueckwaerts"));
    assertEquals(4711L, json.getJsonNumber("lastChangeMillis").longValue());
    assertTrue(json.get("gleisId").toString().contains("G1"));
  }

  @Test
  void json_ohne_gleis_hat_kein_gleisId() {
    JsonObject json = Json.createReader(new StringReader(JsonbWithVisibility.SHORT.toJson(new FahrzeugPosition("V1")))).readObject();

    assertTrue(!json.containsKey("gleisId"));
  }
}
