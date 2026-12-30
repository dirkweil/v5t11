package de.gedoplan.v5t11.fahrzeuge.simulation;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeug;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeugdecoder;
import de.gedoplan.v5t11.fahrzeuge.simulation.Gleisweg.Ort;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Rechenkern der Fahrzeugsimulation.
 * <p>
 * Führt für jedes Zugfahrzeug bzw. Einzelfahrzeug den "wahren" Zustand ({@link FahrzeugSimulation}) und schreibt ihn
 * mit {@link #tick} fort. Ergebnis eines Ticks ist die Menge der belegten Gleise.
 * <p>
 * Reine Rechenklasse ohne CDI und ohne I/O; der Aufrufer liefert Zeit, Zentralenstatus und Fahrzeuge.
 * Nicht thread-sicher; der Aufrufer synchronisiert.
 */
public class SimulationsEngine {

  // Längere Pausen zwischen zwei Ticks (z. B. Debugger, Systemlast) zählen nur so weit
  static final long MAX_DELTA_MS = 1_000L;

  private static class Zustand {
    final FahrzeugSimulation simulation;
    int letzteSollFahrstufe;
    long bewegungAbMillis;

    Zustand(FahrzeugSimulation simulation) {
      this.simulation = simulation;
    }
  }

  private final Map<String, Zustand> zustaende = new LinkedHashMap<>();
  private long letzterTickMillis;

  /**
   * Fahrzeug auf ein Gleis setzen. Das Fahrzeug steht danach.
   * Ein noch nicht simuliertes Fahrzeug wird damit in die Simulation aufgenommen.
   */
  public void setzePosition(String betriebsnummer, Ort ort) {
    Zustand zustand = this.zustaende.get(betriebsnummer);
    if (zustand == null) {
      this.zustaende.put(betriebsnummer, new Zustand(new FahrzeugSimulation(betriebsnummer, ort, 0)));
    } else {
      zustand.simulation.setzeMitte(ort);
      zustand.letzteSollFahrstufe = 0;
      zustand.bewegungAbMillis = 0;
    }
  }

  /**
   * Die aktuell simulierten Fahrzeuge mit ihrem "wahren" Zustand.
   */
  public Map<String, FahrzeugSimulation> getSimulationen() {
    Map<String, FahrzeugSimulation> ergebnis = new LinkedHashMap<>();
    this.zustaende.forEach((betriebsnummer, zustand) -> ergebnis.put(betriebsnummer, zustand.simulation));
    return ergebnis;
  }

  /**
   * Simulation um die seit dem letzten Tick vergangene Zeit fortschreiben.
   * <p>
   * Fahrzeuge, die noch nicht simuliert werden, aber eine Position haben, werden dabei aus dieser Position
   * übernommen (einmalig; danach führt die Simulation ihren eigenen Zustand).
   * Bei ausgeschalteter Gleisspannung stehen alle Fahrzeuge, und es wird nichts belegt.
   *
   * @param jetzt aktuelle Zeit in Millis seit 1970
   * @param fahrbereit Gleisspannung an und kein Kurzschluss
   * @param fahrbetriebSeitMillis Beginn des Fahrbetriebs ({@code 0}: unbekannt)
   * @param fahrzeuge Einzel- und Zugfahrzeuge (keine gezogenen Fahrzeuge)
   * @param weg Gleisverfolgung
   * @param gleisSuche Gleis zu einer Id
   * @param abvSekundenProEinheit Sekunden je Konfigurationseinheit der Anfahr-/Bremsverzögerung (0: keine ABV)
   * @return Ids ({@code name@bereich}) der belegten Gleise
   */
  public Set<String> tick(long jetzt, boolean fahrbereit, long fahrbetriebSeitMillis, Collection<Fahrzeug> fahrzeuge,
      Gleisweg weg, Function<BereichselementId, Optional<Gleis>> gleisSuche, double abvSekundenProEinheit) {
    long dt = this.letzterTickMillis == 0 ? 0 : Math.min(Math.max(jetzt - this.letzterTickMillis, 0), MAX_DELTA_MS);
    this.letzterTickMillis = jetzt;

    Set<String> belegt = new LinkedHashSet<>();

    for (Fahrzeug fahrzeug : fahrzeuge) {
      Zustand zustand = this.zustaende.get(fahrzeug.getBetriebsnummer());
      if (zustand == null) {
        zustand = uebernehmePosition(fahrzeug, gleisSuche);
        if (zustand == null) {
          continue;
        }
      }

      if (!fahrbereit) {
        zustand.simulation.halte();
        continue;
      }

      fortschreiben(fahrzeug, zustand, jetzt, dt, fahrbetriebSeitMillis, weg, abvSekundenProEinheit);

      long halbeLaenge = Math.max(fahrzeug.getLaenge(), 0) / 2L;
      long mmInKette = halbeLaenge + laengeGezogener(fahrzeug);
      for (Gleis gleis : weg.belegteGleise(zustand.simulation.getMitte(), halbeLaenge, mmInKette,
          fahrzeug.isZugGegenlaeufig())) {
        belegt.add(gleis.getId().toString());
      }
    }

    return belegt;
  }

  private Zustand uebernehmePosition(Fahrzeug fahrzeug, Function<BereichselementId, Optional<Gleis>> gleisSuche) {
    FahrzeugPosition position = fahrzeug.getPosition();
    if (position == null || position.getGleisId() == null) {
      return null;
    }
    Gleis gleis = gleisSuche.apply(position.getGleisId()).orElse(null);
    if (gleis == null) {
      return null;
    }

    Zustand zustand = new Zustand(new FahrzeugSimulation(fahrzeug.getBetriebsnummer(),
        new Ort(gleis, position.getAbstand(), position.isZaehlrichtung()), position.getIstFahrstufe()));
    this.zustaende.put(fahrzeug.getBetriebsnummer(), zustand);
    return zustand;
  }

  private void fortschreiben(Fahrzeug fahrzeug, Zustand zustand, long jetzt, long dt, long fahrbetriebSeitMillis,
      Gleisweg weg, double abvSekundenProEinheit) {
    FahrzeugSimulation simulation = zustand.simulation;
    Fahrzeugdecoder decoder = fahrzeug.getFahrzeugdecoder();

    // Soll-Fahrstufe aus dem Decoder
    int soll = 0;
    if (fahrzeug.hatDecoder() && decoder.isAktiv()) {
      soll = decoder.isRueckwaerts() ? -decoder.getFahrstufe() : decoder.getFahrstufe();
    }

    // Anfahren aus dem Stand: Motor läuft erst nach der Motorstartverzögerung (wie im Positionsdienst)
    if (simulation.getIstFahrstufe() == 0 && zustand.letzteSollFahrstufe == 0 && soll != 0) {
      // Start ist der Zeitpunkt der Decoder-Änderung, frühestens der Beginn dieses Intervalls
      long start = Math.max(decoder.getLastChangeMillis(), jetzt - dt);
      zustand.bewegungAbMillis = start
          + (fahrzeug.isMotorStartVerzoegerungAktiv() ? Math.max(fahrzeug.getMotorStartVerzoegerung(), 0) : 0);
    }
    zustand.letzteSollFahrstufe = soll;

    // Zeiten ohne Fahrbetrieb und vor dem Anlaufen des Motors zählen nicht
    long wirksamDt = dt;
    if (fahrbetriebSeitMillis > 0) {
      wirksamDt = Math.min(wirksamDt, jetzt - fahrbetriebSeitMillis);
    }
    if (zustand.bewegungAbMillis > 0) {
      wirksamDt = Math.min(wirksamDt, jetzt - zustand.bewegungAbMillis);
    }
    if (wirksamDt <= 0) {
      return;
    }

    // Eine eingeschaltete Funktion kann die ABV deaktivieren: dann folgt die Ist- sofort der Soll-Fahrstufe
    boolean abvAus = fahrzeug.isAbvDeaktiviert() || !fahrzeug.hatDecoder();
    double rateBeschl = abvAus ? Double.POSITIVE_INFINITY : rate(decoder, decoder.getAbvBeschleunigung(), abvSekundenProEinheit);
    double rateBrems = abvAus ? Double.POSITIVE_INFINITY : rate(decoder, decoder.getAbvBremsung(), abvSekundenProEinheit);

    boolean rueckwaerts = simulation.getIstFahrstufe() != 0 ? simulation.getIstFahrstufe() < 0 : soll < 0;
    simulation.schritt(wirksamDt, soll, rateBeschl, rateBrems,
        fs -> fahrzeug.getGeschwindigkeit(Math.abs(fs), fs < 0), frontOffset(fahrzeug, rueckwaerts), weg);
  }

  /**
   * Änderungsrate der Fahrstufe in Stufen/s für eine ABV-Einstellung.
   */
  private static double rate(Fahrzeugdecoder decoder, int abv, double abvSekundenProEinheit) {
    double sekunden = abv * abvSekundenProEinheit;
    return sekunden > 0 ? decoder.getDecoderAdr().getSystemTyp().getMaxFahrstufe() / sekunden : Double.POSITIVE_INFINITY;
  }

  /**
   * Abstand von der Mitte des Zugfahrzeugs bis zur Front des Zuges in Fahrtrichtung (mm).
   * Beim Ziehen bzw. Einzelfahrzeug ist das die halbe Länge des Zugfahrzeugs, beim Schieben reicht die Kette gezogener
   * Fahrzeuge bis zur Front.
   */
  private static long frontOffset(Fahrzeug fahrzeug, boolean rueckwaerts) {
    long offset = Math.max(fahrzeug.getLaenge(), 0) / 2L;
    if (!fahrzeug.getGezogeneFahrzeuge().isEmpty() && fahrzeug.isZugGegenlaeufig() != rueckwaerts) {
      offset += laengeGezogener(fahrzeug);
    }
    return offset;
  }

  private static long laengeGezogener(Fahrzeug fahrzeug) {
    long summe = 0;
    for (Fahrzeug gezogen : fahrzeug.getGezogeneFahrzeuge()) {
      summe += Math.max(gezogen.getLaenge(), 0);
    }
    return summe;
  }
}
