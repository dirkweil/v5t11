package de.gedoplan.v5t11.leitstand.webui;

import de.gedoplan.v5t11.leitstand.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.leitstand.entity.stellwerk.StellwerkRichtung;

import java.util.List;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StellwerkDrawCommandBuilderFahrzeugTest {

  private static final List<StellwerkRichtung> W_O = List.of(StellwerkRichtung.W, StellwerkRichtung.O);

  @Test
  void fahrt_in_zaehlrichtung_zeigt_zur_zweiten_richtung() {
    JsonObject cmd = command(position("BR 218 001", true, false, 1250), W_O);

    JsonObject v = cmd.getJsonObject("v");
    assertEquals("BR", v.getString("o"));
    assertEquals("218 001", v.getString("u"));
    assertEquals("O", v.getString("r"));
    assertEquals("BR 218 001 (1,25 m vom Gleisanfang)", cmd.getString("t"));
  }

  @Test
  void fahrt_gegen_zaehlrichtung_zeigt_zur_ersten_richtung() {
    JsonObject cmd = command(position("V100", true, true, 0), W_O);

    assertEquals("W", cmd.getJsonObject("v").getString("r"));
    assertEquals("", cmd.getJsonObject("v").getString("u"));
  }

  private static FahrzeugPosition position(String betriebsnummer, boolean zaehlrichtung, boolean rueckwaerts, int abstand) {
    FahrzeugPosition position = new FahrzeugPosition();
    position.setBetriebsnummer(betriebsnummer);
    position.setZaehlrichtung(zaehlrichtung);
    position.setRueckwaerts(rueckwaerts);
    position.setAbstand(abstand);
    return position;
  }

  private static JsonObject command(FahrzeugPosition position, List<StellwerkRichtung> richtungen) {
    JsonObjectBuilder builder = Json.createObjectBuilder();
    StellwerkDrawCommandBuilder.addFahrzeug(position, richtungen, builder);
    return builder.build();
  }
}
