package de.gedoplan.v5t11.leitstand.webui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.gedoplan.v5t11.leitstand.entity.fahrzeug.FahrzeugPosition;

import org.junit.jupiter.api.Test;

class StellwerkViewFahrzeugTest {

  @Test
  void fahrzeugzeile_zeigt_betriebsnummer_abstand_und_richtung() {
    assertEquals("103 003 - 1250 mm, in Zählrichtung", StellwerkView.formatFahrzeug(position(true, false)));
    assertEquals("103 003 - 1250 mm, gegen Zählrichtung", StellwerkView.formatFahrzeug(position(true, true)));
    assertEquals("103 003 - 1250 mm, gegen Zählrichtung", StellwerkView.formatFahrzeug(position(false, false)));
    assertEquals("103 003 - 1250 mm, in Zählrichtung", StellwerkView.formatFahrzeug(position(false, true)));
  }

  private static FahrzeugPosition position(boolean zaehlrichtung, boolean rueckwaerts) {
    FahrzeugPosition position = new FahrzeugPosition();
    position.setBetriebsnummer("103 003");
    position.setAbstand(1250);
    position.setZaehlrichtung(zaehlrichtung);
    position.setRueckwaerts(rueckwaerts);
    return position;
  }
}
