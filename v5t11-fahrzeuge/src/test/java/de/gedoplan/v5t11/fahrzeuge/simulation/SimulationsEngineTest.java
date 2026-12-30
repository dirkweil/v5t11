package de.gedoplan.v5t11.fahrzeuge.simulation;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeug;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeugdecoder;
import de.gedoplan.v5t11.fahrzeuge.service.ParcoursService.Nachbar;
import de.gedoplan.v5t11.fahrzeuge.simulation.Gleisweg.Ort;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import de.gedoplan.v5t11.util.domain.attribute.DecoderAdr;
import de.gedoplan.v5t11.util.domain.attribute.SystemTyp;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulationsEngineTest {

  static final long T0 = 10_000;

  Gleis g1;
  Gleis g2;
  Gleisweg weg;
  Map<BereichselementId, Gleis> gleise;
  SimulationsEngine engine;
  Fahrzeug f;
  Fahrzeugdecoder decoder;

  @BeforeEach
  void init() {
    this.g1 = GleiswegTest.gleis("G1@B", 1000);
    this.g2 = GleiswegTest.gleis("G2@B", 500);
    this.gleise = Map.of(this.g1.getId(), this.g1, this.g2.getId(), this.g2);
    this.weg = new Gleisweg((g, inZ) -> {
      if (g == this.g1 && inZ) {
        return Optional.of(new Nachbar(this.g2, true));
      }
      if (g == this.g2 && !inZ) {
        return Optional.of(new Nachbar(this.g1, false));
      }
      return Optional.empty();
    });
    this.engine = new SimulationsEngine();

    this.f = fahrzeug("V1", 100, this.g1, 100);
    this.decoder = this.f.getFahrzeugdecoder();
  }

  private Fahrzeug fahrzeug(String nr, int laenge, Gleis gleis, int abstand) {
    Fahrzeug fz = new Fahrzeug(nr);
    fz.setLaenge(laenge);
    Fahrzeugdecoder d = new Fahrzeugdecoder(null, new DecoderAdr(SystemTyp.DCC, 3), new ArrayList<>(), new ArrayList<>());
    d.setAktiv(true);
    fz.setFahrzeugdecoder(d);
    // 1 Fahrstufe = 100 mm/s
    for (int fs = 1; fs <= 10; ++fs) {
      fz.getGeschwindigkeit().put(fs, fs * 100_000L);
      fz.getGeschwindigkeit().put(-fs, fs * 100_000L);
    }
    FahrzeugPosition p = fz.getPosition();
    if (gleis != null) {
      p.setGleisId(gleis.getId());
      p.setAbstand(abstand);
      p.setZaehlrichtung(true);
    }
    return fz;
  }

  private Set<String> tick(long jetzt, boolean fahrbereit, long fahrbetriebSeit, Fahrzeug... fahrzeuge) {
    return this.engine.tick(jetzt, fahrbereit, fahrbetriebSeit, List.of(fahrzeuge), this.weg,
        id -> Optional.ofNullable(this.gleise.get(id)), 0);
  }

  private Ort mitte(String nr) {
    return this.engine.getSimulationen().get(nr).getMitte();
  }

  @Test
  void ersterTickUebernimmtPositionOhneBewegung() {
    assertEquals(Set.of("G1@B"), tick(T0, true, 0, this.f));
    assertEquals(new Ort(this.g1, 100, true), mitte("V1"));
  }

  @Test
  void fahrt() {
    tick(T0, true, 0, this.f);
    this.decoder.setFahrstufe(5);
    assertEquals(Set.of("G1@B"), tick(T0 + 1000, true, 0, this.f));
    assertEquals(new Ort(this.g1, 600, true), mitte("V1"));
  }

  @Test
  void fahrtUeberGleisgrenzeBelegtBeideGleise() {
    this.f.getPosition().setAbstand(900);
    tick(T0, true, 0, this.f);
    this.decoder.setFahrstufe(5);
    // 500 mm weiter: Mitte 1400 -> g2 bei 400; Fahrzeug (100 mm) auf 350..450 -> nur g2
    assertEquals(Set.of("G2@B"), tick(T0 + 1000, true, 0, this.f));
    // 100 mm weiter... Mitte nahe der Grenze: 1000 - 50 .. 1000 + 50 belegt beide
    this.engine.setzePosition("V1", new Ort(this.g1, 1000, true));
    assertEquals(Set.of("G1@B", "G2@B"), tick(T0 + 1000, true, 0, this.f));
  }

  @Test
  void ohneGleisspannungStehtAllesUndNichtsIstBelegt() {
    tick(T0, true, 0, this.f);
    this.decoder.setFahrstufe(5);
    assertEquals(Set.of(), tick(T0 + 1000, false, 0, this.f));
    assertEquals(new Ort(this.g1, 100, true), mitte("V1"));
    assertEquals(0.0, this.engine.getSimulationen().get("V1").getIstFahrstufe());
  }

  @Test
  void zeitVorBeginnDesFahrbetriebsZaehltNicht() {
    tick(T0, true, 0, this.f);
    this.decoder.setFahrstufe(5);
    // Fahrbetrieb erst seit 200 ms: nur 200 ms Fahrt = 100 mm
    tick(T0 + 1000, true, T0 + 800, this.f);
    assertEquals(new Ort(this.g1, 200, true), mitte("V1"));
  }

  @Test
  void motorStartVerzoegerung() {
    this.f.setMotorStartVerzoegerung(500);
    tick(T0, true, 0, this.f);
    this.decoder.setFahrstufe(5);
    // 1000 ms, davon 500 ms Anlaufzeit: 500 ms Fahrt = 250 mm
    tick(T0 + 1000, true, 0, this.f);
    assertEquals(new Ort(this.g1, 350, true), mitte("V1"));
  }

  @Test
  void inaktiverDecoderSteht() {
    tick(T0, true, 0, this.f);
    this.decoder.setFahrstufe(5);
    this.decoder.setAktiv(false);
    tick(T0 + 1000, true, 0, this.f);
    assertEquals(new Ort(this.g1, 100, true), mitte("V1"));
  }

  @Test
  void rueckwaertsfahrt() {
    this.f.getPosition().setAbstand(600);
    tick(T0, true, 0, this.f);
    this.decoder.setFahrstufe(5);
    this.decoder.setRueckwaerts(true);
    tick(T0 + 1000, true, 0, this.f);
    assertEquals(new Ort(this.g1, 100, true), mitte("V1"));
  }

  @Test
  void fahrzeugOhnePositionWirdNichtSimuliertBisManEsSetzt() {
    Fahrzeug ohne = fahrzeug("V2", 100, null, 0);
    assertEquals(Set.of(), tick(T0, true, 0, ohne));
    assertTrue(this.engine.getSimulationen().isEmpty());

    this.engine.setzePosition("V2", new Ort(this.g2, 250, true));
    assertEquals(Set.of("G2@B"), tick(T0 + 100, true, 0, ohne));
  }

  @Test
  void positionAusDerDbWirdNurEinmalUebernommen() {
    tick(T0, true, 0, this.f);
    this.f.getPosition().setAbstand(800);
    tick(T0 + 100, true, 0, this.f);
    assertEquals(new Ort(this.g1, 100, true), mitte("V1"));
  }

  @Test
  void zugMitGezogenemFahrzeugBelegtGesamtlaenge() {
    // Zugfahrzeug 100 mm, ein Wagen 300 mm in Zählrichtung (zugGegenlaeufig): von 900 bis 1300 bei Mitte 950
    Fahrzeug zug = fahrzeug("Z", 100, this.g1, 950);
    zug.setZugGegenlaeufig(true);
    zug.getGezogeneFahrzeuge().add(fahrzeug("W", 300, null, 0));
    assertEquals(Set.of("G1@B", "G2@B"), tick(T0, true, 0, zug));
  }

  @Test
  void stehenAmGleisendeBleibtBelegt() {
    this.f.getPosition().setGleisId(this.g2.getId());
    this.f.getPosition().setAbstand(300);
    tick(T0, true, 0, this.f);
    this.decoder.setFahrstufe(5);
    // Front (Mitte + 50) erreicht das Ende bei 500: Mitte bleibt bei 450
    assertEquals(Set.of("G2@B"), tick(T0 + 1000, true, 0, this.f));
    assertEquals(new Ort(this.g2, 450, true), mitte("V1"));
    assertEquals(0.0, this.engine.getSimulationen().get("V1").getIstFahrstufe());
  }
}
