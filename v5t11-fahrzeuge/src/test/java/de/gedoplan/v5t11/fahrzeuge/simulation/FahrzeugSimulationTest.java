package de.gedoplan.v5t11.fahrzeuge.simulation;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.fahrzeuge.service.ParcoursService.Nachbar;
import de.gedoplan.v5t11.fahrzeuge.simulation.Gleisweg.Ort;

import java.util.Optional;
import java.util.function.IntToLongFunction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FahrzeugSimulationTest {

  static final double INF = Double.POSITIVE_INFINITY;

  // 1 Fahrstufe = 100 mm/s
  static final IntToLongFunction PROFIL = fs -> Math.abs(fs) * 100_000L;

  Gleis g1;
  Gleis g2;
  Gleisweg weg;

  @BeforeEach
  void init() {
    this.g1 = GleiswegTest.gleis("G1@B", 1000);
    this.g2 = GleiswegTest.gleis("G2@B", 500);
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

  @Test
  void konstantfahrt() {
    FahrzeugSimulation sim = new FahrzeugSimulation("V1", new Ort(this.g1, 100, true), 0);
    sim.schritt(1000, 5, INF, INF, PROFIL, 0, this.weg);
    assertEquals(new Ort(this.g1, 600, true), sim.getMitte());
    assertEquals(5.0, sim.getIstFahrstufe());
  }

  @Test
  void rueckwaertsfahrt() {
    FahrzeugSimulation sim = new FahrzeugSimulation("V1", new Ort(this.g1, 600, true), 0);
    sim.schritt(1000, -5, INF, INF, PROFIL, 0, this.weg);
    assertEquals(new Ort(this.g1, 100, true), sim.getMitte());
    assertEquals(-5.0, sim.getIstFahrstufe());
  }

  @Test
  void gleiswechsel() {
    FahrzeugSimulation sim = new FahrzeugSimulation("V1", new Ort(this.g1, 900, true), 0);
    sim.schritt(1000, 5, INF, INF, PROFIL, 0, this.weg);
    assertEquals(new Ort(this.g2, 400, true), sim.getMitte());
  }

  @Test
  void anfahrverzoegerung() {
    // 10 Stufen/s: nach 1 s Fahrstufe 10, mittlere Geschwindigkeit 500 mm/s -> 500 mm
    FahrzeugSimulation sim = new FahrzeugSimulation("V1", new Ort(this.g1, 100, true), 0);
    sim.schritt(1000, 10, 10, 10, PROFIL, 0, this.weg);
    assertEquals(10.0, sim.getIstFahrstufe());
    assertEquals(600, sim.getMitte().abstand());
  }

  @Test
  void bremsverzoegerung() {
    FahrzeugSimulation sim = new FahrzeugSimulation("V1", new Ort(this.g1, 100, true), 10);
    sim.schritt(1000, 0, 10, 10, PROFIL, 0, this.weg);
    assertEquals(0.0, sim.getIstFahrstufe());
    assertEquals(600, sim.getMitte().abstand());
  }

  @Test
  void stillstand() {
    FahrzeugSimulation sim = new FahrzeugSimulation("V1", new Ort(this.g1, 100, true), 0);
    sim.schritt(1000, 0, INF, INF, PROFIL, 0, this.weg);
    assertEquals(new Ort(this.g1, 100, true), sim.getMitte());
    assertEquals(0.0, sim.getIstFahrstufe());
  }

  @Test
  void gleisendeHaeltDasFahrzeugAn() {
    FahrzeugSimulation sim = new FahrzeugSimulation("V1", new Ort(this.g2, 400, true), 0);
    sim.schritt(1000, 5, INF, INF, PROFIL, 0, this.weg);
    assertEquals(new Ort(this.g2, 500, true), sim.getMitte());
    assertEquals(0.0, sim.getIstFahrstufe());
  }

  @Test
  void gleisendeBeruecksichtigtDieFront() {
    // Front liegt 100 mm vor der Mitte: Mitte bleibt 100 mm vor dem Gleisende stehen
    FahrzeugSimulation sim = new FahrzeugSimulation("V1", new Ort(this.g2, 300, true), 0);
    sim.schritt(1000, 5, INF, INF, PROFIL, 100, this.weg);
    assertEquals(new Ort(this.g2, 400, true), sim.getMitte());
    assertEquals(0.0, sim.getIstFahrstufe());
  }

  @Test
  void auslaufenNachRichtungswechselBewegtSichInAlteRichtung() {
    // Fährt vorwärts (Stufe 5), soll jetzt rückwärts: erst auf 0 bremsen (5 Stufen/s -> 1 s), dabei noch 250 mm vorwärts
    FahrzeugSimulation sim = new FahrzeugSimulation("V1", new Ort(this.g1, 100, true), 5);
    sim.schritt(1000, -5, 5, 5, PROFIL, 0, this.weg);
    assertEquals(0.0, sim.getIstFahrstufe());
    assertEquals(350, sim.getMitte().abstand());
  }

  @Test
  void setzeMitteHaeltAn() {
    FahrzeugSimulation sim = new FahrzeugSimulation("V1", new Ort(this.g1, 100, true), 5);
    sim.setzeMitte(new Ort(this.g2, 50, false));
    assertEquals(new Ort(this.g2, 50, false), sim.getMitte());
    assertEquals(0.0, sim.getIstFahrstufe());
  }
}
