package de.gedoplan.v5t11.fahrzeuge.simulation;

import de.gedoplan.v5t11.fahrzeuge.service.FahrzeugPositionService;
import de.gedoplan.v5t11.fahrzeuge.service.FahrzeugPositionService.Bewegung;
import de.gedoplan.v5t11.fahrzeuge.simulation.Gleisweg.Ergebnis;
import de.gedoplan.v5t11.fahrzeuge.simulation.Gleisweg.Ort;

import java.util.function.IntToLongFunction;

import lombok.Getter;

/**
 * "Wahrer" Zustand eines simulierten Fahrzeugs (bzw. Zugfahrzeugs).
 * <p>
 * Reine Rechenklasse ohne CDI und ohne I/O. Sie ist vom Positionsdienst unabhängig: Dort wird die Position
 * geschätzt, hier wird sie als gegeben geführt und fortgeschrieben.
 */
public class FahrzeugSimulation {

  @Getter
  private final String betriebsnummer;

  /** Mitte des Zugfahrzeugs. */
  @Getter
  private Ort mitte;

  /** Tatsächliche Fahrstufe, vorzeichenbehaftet (negativ: rückwärts). */
  @Getter
  private double istFahrstufe;

  public FahrzeugSimulation(String betriebsnummer, Ort mitte, double istFahrstufe) {
    this.betriebsnummer = betriebsnummer;
    this.mitte = mitte;
    this.istFahrstufe = istFahrstufe;
  }

  /**
   * Position setzen (z. B. "auf Gleis setzen"). Das Fahrzeug steht danach.
   */
  public void setzeMitte(Ort mitte) {
    this.mitte = mitte;
    this.istFahrstufe = 0;
  }

  /**
   * Fahrzeug anhalten (z. B. bei ausgeschalteter Gleisspannung). Es steht danach ohne Ausrollen.
   */
  public void halte() {
    this.istFahrstufe = 0;
  }

  /**
   * Fahrzeug um ein Zeitintervall fortschreiben.
   * <p>
   * Die tatsächliche Fahrstufe läuft der Soll-Fahrstufe mit Anfahr-/Bremsverzögerung hinterher. Erreicht die Front des
   * Zuges ein Gleisende ohne Nachbarn, bleibt das Fahrzeug dort stehen (Geschwindigkeit 0).
   *
   * @param dtMillis Intervalllänge in ms
   * @param sollFahrstufe Soll-Fahrstufe, vorzeichenbehaftet (negativ: rückwärts)
   * @param rateBeschl Beschleunigungsrate in Stufen/s ({@link Double#POSITIVE_INFINITY}: sofort)
   * @param rateBrems Bremsrate in Stufen/s ({@link Double#POSITIVE_INFINITY}: sofort)
   * @param geschwindigkeit Geschwindigkeit in µm/s für eine vorzeichenbehaftete ganzzahlige Fahrstufe (Betrag)
   * @param frontOffsetMm Abstand von der Mitte des Zugfahrzeugs bis zur Front in Fahrtrichtung in mm
   * @param weg Gleisverfolgung
   */
  public void schritt(long dtMillis, int sollFahrstufe, double rateBeschl, double rateBrems,
      IntToLongFunction geschwindigkeit, long frontOffsetMm, Gleisweg weg) {
    Bewegung bewegung = FahrzeugPositionService.rampe(dtMillis, this.istFahrstufe, sollFahrstufe, rateBeschl, rateBrems,
        geschwindigkeit);
    this.istFahrstufe = bewegung.istFahrstufe();

    long strecke = Math.abs(bewegung.streckeMm());
    if (strecke == 0) {
      return;
    }

    // Die Richtung der Bewegung kann von der Soll-Richtung abweichen (Ausrollen nach Richtungswechsel)
    boolean rueckwaerts = bewegung.streckeMm() < 0;
    boolean inZR = this.mitte.zaehlrichtung() != rueckwaerts;

    // Front verschieben; an einem Gleisende ohne Nachbarn bleibt sie dort stehen
    Ergebnis front = weg.verschiebe(this.mitte, strecke + frontOffsetMm, inZR);

    // Mitte aus der Front zurückrechnen
    Ort neueMitte = front.ort();
    if (frontOffsetMm > 0) {
      boolean frontInZR = front.ort().zaehlrichtung() != rueckwaerts;
      neueMitte = weg.verschiebe(front.ort(), frontOffsetMm, !frontInZR).ort();
    }

    this.mitte = neueMitte;
    if (front.amEnde()) {
      this.istFahrstufe = 0;
    }
  }
}
