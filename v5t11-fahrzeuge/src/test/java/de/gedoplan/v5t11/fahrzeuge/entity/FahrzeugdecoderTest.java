package de.gedoplan.v5t11.fahrzeuge.entity;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugKonfiguration;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeugdecoder;
import de.gedoplan.v5t11.util.domain.attribute.SystemTyp;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FahrzeugdecoderTest {

  private static Fahrzeugdecoder decoder(SystemTyp systemTyp, FahrzeugKonfiguration... konfigurationen) {
    Fahrzeugdecoder.FahrzeugdecoderBuilder builder = Fahrzeugdecoder.builder().systemTyp(systemTyp).adresse(3);
    for (FahrzeugKonfiguration k : konfigurationen) {
      builder.konfiguration(k);
    }
    return builder.build();
  }

  private static FahrzeugKonfiguration konfig(int nr, Integer soll) {
    return new FahrzeugKonfiguration(nr, soll, "x");
  }

  @Test
  void dccLiestCv3UndCv4() {
    Fahrzeugdecoder d = decoder(SystemTyp.DCC, konfig(3, 7), konfig(4, 5), konfig(11, 99), konfig(12, 98));
    assertEquals(7, d.getAbvBeschleunigung());
    assertEquals(5, d.getAbvBremsung());
  }

  @Test
  void sx2LiestPar11UndPar12() {
    Fahrzeugdecoder d = decoder(SystemTyp.SX2, konfig(3, 1), konfig(4, 2), konfig(11, 8), konfig(12, 6));
    assertEquals(8, d.getAbvBeschleunigung());
    assertEquals(6, d.getAbvBremsung());
  }

  @Test
  void sx1HatKeineAbv() {
    Fahrzeugdecoder d = decoder(SystemTyp.SX1, konfig(3, 7), konfig(4, 5), konfig(11, 8), konfig(12, 6));
    assertEquals(0, d.getAbvBeschleunigung());
    assertEquals(0, d.getAbvBremsung());
  }

  @Test
  void ohneDecoderHatKeineAbv() {
    Fahrzeugdecoder d = decoder(SystemTyp.NONE);
    assertEquals(0, d.getAbvBeschleunigung());
    assertEquals(0, d.getAbvBremsung());
  }

  @Test
  void fehlendeKonfigurationUndFehlenderSollwertErgebenNull() {
    Fahrzeugdecoder d = decoder(SystemTyp.DCC, konfig(4, null));
    assertEquals(0, d.getAbvBeschleunigung());
    assertEquals(0, d.getAbvBremsung());
  }
}
