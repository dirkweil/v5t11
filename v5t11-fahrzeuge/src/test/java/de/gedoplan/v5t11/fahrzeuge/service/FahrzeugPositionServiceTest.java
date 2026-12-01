package de.gedoplan.v5t11.fahrzeuge.service;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.fahrzeuge.service.ParcoursService.Nachbar;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import org.jboss.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FahrzeugPositionServiceTest {

  private FahrzeugPositionService service;
  private Gleis g1;
  private Gleis g2;
  private Gleis g3;
  private FahrzeugPosition position;

  // Nachbarn: (g1, vor) -> g2; (g2, nach) -> g1 [Zählrichtung von g1 vorwärts]; (g1, nach) -> g3 gegenläufig
  private BiFunction<Gleis, Boolean, Optional<Nachbar>> suche;

  @BeforeEach
  void init() {
    this.service = new FahrzeugPositionService();
    this.service.logger = Logger.getLogger(FahrzeugPositionServiceTest.class);

    this.g1 = gleis("G1@B", 1000);
    this.g2 = gleis("G2@B", 500);
    this.g3 = gleis("G3@B", 800);

    this.suche = (g, inZ) -> {
      if (g == this.g1 && inZ) {
        return Optional.of(new Nachbar(this.g2, true));
      }
      if (g == this.g2 && !inZ) {
        return Optional.of(new Nachbar(this.g1, false));
      }
      if (g == this.g1 && !inZ) {
        return Optional.of(new Nachbar(this.g3, false));
      }
      return Optional.empty();
    };

    this.position = new FahrzeugPosition("V1");
    this.position.setGleisId(this.g1.getId());
  }

  private static Gleis gleis(String id, Integer laenge) {
    Gleis gleis = new Gleis(BereichselementId.fromString(id));
    gleis.setLaenge(laenge);
    return gleis;
  }

  @Test
  void innerhalbGleis() {
    this.position.setAbstand(100);
    assertTrue(this.service.bewege(this.position, this.g1, 200, this.suche));
    assertEquals(300, this.position.getAbstand());
    assertEquals(this.g1.getId(), this.position.getGleisId());
  }

  @Test
  void rueckwaertsInnerhalbGleis() {
    this.position.setAbstand(500);
    this.position.setRueckwaerts(true);
    this.service.bewege(this.position, this.g1, 200, this.suche);
    assertEquals(300, this.position.getAbstand());
    assertTrue(this.position.isZaehlrichtung());
  }

  @Test
  void wechselInZaehlrichtung() {
    this.position.setAbstand(900);
    this.service.bewege(this.position, this.g1, 150, this.suche);
    assertEquals(this.g2.getId(), this.position.getGleisId());
    assertEquals(50, this.position.getAbstand());
    assertTrue(this.position.isZaehlrichtung());
  }

  @Test
  void wechselGegenZaehlrichtung() {
    this.position.setAbstand(50);
    this.position.setRueckwaerts(true);
    this.service.bewege(this.position, this.g1, 100, this.suche);
    // Nachbar g3 wird gegen seine Zählrichtung durchfahren: Abstand vom Ende, Fahrtrichtung bleibt relativ zur Zählung gleich
    assertEquals(this.g3.getId(), this.position.getGleisId());
    assertEquals(750, this.position.getAbstand());
    assertTrue(this.position.isZaehlrichtung());
  }

  @Test
  void wechselMitRichtungsumkehrZurZaehlung() {
    // g1 in Zählrichtung verlassen, Nachbar g3 wird aber gegen seine Zählrichtung durchfahren
    BiFunction<Gleis, Boolean, Optional<Nachbar>> s = (g, inZ) -> Optional.of(new Nachbar(this.g3, false));
    this.position.setAbstand(900);
    this.service.bewege(this.position, this.g1, 150, s);
    assertEquals(this.g3.getId(), this.position.getGleisId());
    assertEquals(750, this.position.getAbstand());
    assertFalse(this.position.isZaehlrichtung());
  }

  @Test
  void ueberMehrereGleise() {
    this.position.setAbstand(900);
    this.service.bewege(this.position, this.g1, 100 + 500 + 100, this.suche);
    // g1 -> g2 (500) -> kein Nachbar nach g2: klemmt am Ende von g2
    assertEquals(this.g2.getId(), this.position.getGleisId());
    assertEquals(500, this.position.getAbstand());
  }

  @Test
  void stumpfgleisKlemmt() {
    this.position.setGleisId(this.g2.getId());
    this.position.setAbstand(400);
    this.service.bewege(this.position, this.g2, 300, this.suche);
    assertEquals(500, this.position.getAbstand());
  }

  @Test
  void gleisOhneLaenge() {
    Gleis g = gleis("G4@B", null);
    this.position.setGleisId(g.getId());
    this.position.setAbstand(100);
    this.service.bewege(this.position, g, 5000, this.suche);
    assertEquals(5100, this.position.getAbstand());
  }

  @Test
  void keineAenderung() {
    this.position.setAbstand(100);
    assertFalse(this.service.bewege(this.position, this.g1, 0, this.suche));
  }

  // ---------- Verschiebung für gezogene Fahrzeuge ----------

  @Test
  void kettePositionInnerhalbGleis() {
    // Kette gegen Zählrichtung ab Abstand 600
    var ziel = this.service.verschiebe("V2", this.g1, 600 - 300, true, false, true, this.suche);
    assertEquals(this.g1, ziel.gleis());
    assertEquals(300, ziel.abstand());
    assertTrue(ziel.zaehlrichtung());
  }

  @Test
  void ketteUeberGleisende() {
    // Abstand 1200 in Zählrichtung: 200 Überhang auf g2
    var ziel = this.service.verschiebe("V2", this.g1, 1200, true, true, true, this.suche);
    assertEquals(this.g2, ziel.gleis());
    assertEquals(200, ziel.abstand());
    assertTrue(ziel.zaehlrichtung());
  }

  @Test
  void ketteUeberGleisanfangMitRichtungsumkehr() {
    // Abstand -100 gegen Zählrichtung: g3 wird gegen seine Zählrichtung betreten -> 800 - 100
    var ziel = this.service.verschiebe("V2", this.g1, -100, true, false, true, this.suche);
    assertEquals(this.g3, ziel.gleis());
    assertEquals(700, ziel.abstand());
    assertFalse(ziel.zaehlrichtung());
  }

  @Test
  void ketteStumpfgleisKlemmt() {
    var ziel = this.service.verschiebe("V2", this.g2, 900, true, true, true, this.suche);
    assertEquals(this.g2, ziel.gleis());
    assertEquals(500, ziel.abstand());
  }

  @Test
  void ketteGleisOhneLaengeUnbekannt() {
    Gleis ohne = gleis("G9@B", null);
    var ziel = this.service.verschiebe("V2", ohne, 100, true, true, true, this.suche);
    assertEquals(null, ziel.gleis());
  }
}
