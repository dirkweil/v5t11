package de.gedoplan.v5t11.fahrzeuge.simulation;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.fahrzeuge.service.ParcoursService.Nachbar;
import de.gedoplan.v5t11.fahrzeuge.simulation.Gleisweg.Ergebnis;
import de.gedoplan.v5t11.fahrzeuge.simulation.Gleisweg.Ort;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GleiswegTest {

  // g1 (1000 mm) -> g2 (500 mm) in Zählrichtung; dahinter und davor nichts
  Gleis g1;
  Gleis g2;
  Gleisweg weg;

  @BeforeEach
  void init() {
    this.g1 = gleis("G1@B", 1000);
    this.g2 = gleis("G2@B", 500);
    this.weg = new Gleisweg((g, inZ) -> {
      if (g == this.g1 && inZ) {
        return Optional.of(new Nachbar(this.g2, true));
      }
      if (g == this.g2 && !inZ) {
        return Optional.of(new Nachbar(this.g1, false));
      }
      return Optional.empty();
    });
  }

  static Gleis gleis(String id, int laenge) {
    Gleis gleis = new Gleis(BereichselementId.fromString(id));
    gleis.setLaenge(laenge);
    return gleis;
  }

  @Test
  void verschiebeImGleis() {
    Ergebnis e = this.weg.verschiebe(new Ort(this.g1, 100, true), 300, true);
    assertEquals(new Ort(this.g1, 400, true), e.ort());
    assertFalse(e.amEnde());
  }

  @Test
  void verschiebeUeberGleisgrenze() {
    Ergebnis e = this.weg.verschiebe(new Ort(this.g1, 900, true), 300, true);
    assertEquals(new Ort(this.g2, 200, true), e.ort());
    assertFalse(e.amEnde());
  }

  @Test
  void verschiebeGegenZaehlrichtungUeberGleisgrenze() {
    Ergebnis e = this.weg.verschiebe(new Ort(this.g2, 100, true), 300, false);
    assertEquals(new Ort(this.g1, 800, true), e.ort());
    assertFalse(e.amEnde());
  }

  @Test
  void verschiebeAmGleisendeStoppt() {
    Ergebnis e = this.weg.verschiebe(new Ort(this.g2, 400, true), 300, true);
    assertEquals(new Ort(this.g2, 500, true), e.ort());
    assertTrue(e.amEnde());
  }

  @Test
  void belegungEinGleis() {
    Set<Gleis> belegt = this.weg.belegteGleise(new Ort(this.g1, 500, true), 100, 100, false);
    assertEquals(Set.of(this.g1), belegt);
  }

  @Test
  void belegungUeberGleisgrenze() {
    // Kette gegen Zählrichtung (zugGegenlaeufig false, Zugfahrzeug in Zählrichtung): Zugende bei 1050 (auf g2)
    Set<Gleis> belegt = this.weg.belegteGleise(new Ort(this.g1, 950, true), 100, 100, false);
    assertEquals(Set.of(this.g1, this.g2), belegt);
  }

  @Test
  void zugEndetGenauAnGleisgrenzeBelegtNachbarNicht() {
    Set<Gleis> belegt = this.weg.belegteGleise(new Ort(this.g1, 900, true), 100, 0, false);
    assertEquals(Set.of(this.g1), belegt);
  }

  @Test
  void belegungMitKetteInZaehlrichtung() {
    // zugGegenlaeufig: Kette liegt in Zählrichtung (hier von 850 bis 1350)
    Set<Gleis> belegt = this.weg.belegteGleise(new Ort(this.g1, 950, true), 100, 400, true);
    assertEquals(Set.of(this.g1, this.g2), belegt);
  }

  @Test
  void belegungEndetAmGleisende() {
    Set<Gleis> belegt = this.weg.belegteGleise(new Ort(this.g2, 400, true), 0, 400, true);
    assertEquals(Set.of(this.g2), belegt);
  }
}
