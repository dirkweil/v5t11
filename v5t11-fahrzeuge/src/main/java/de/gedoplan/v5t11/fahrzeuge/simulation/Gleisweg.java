package de.gedoplan.v5t11.fahrzeuge.simulation;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.fahrzeuge.service.ParcoursService.Nachbar;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Bewegung entlang der Gleise für die Fahrzeugsimulation.
 * <p>
 * Reine Rechenklasse ohne CDI und ohne I/O. Die Nachbarsuche (abhängig von den Weichenstellungen) wird von außen
 * vorgegeben, produktiv {@code ParcoursService::findNachbar}.
 */
public class Gleisweg {

  // Schutz gegen Endlosschleifen bei fehlerhaften Gleisdaten
  private static final int MAX_GLEISWECHSEL = 100;

  /**
   * Ort auf einem Gleis.
   *
   * @param gleis Gleis
   * @param abstand Abstand vom Gleisanfang (in Zählrichtung) in mm
   * @param zaehlrichtung Ist das Fahrzeug in Zählrichtung ausgerichtet, d. h. fährt es vorwärts in Zählrichtung?
   */
  public record Ort(Gleis gleis, long abstand, boolean zaehlrichtung) {
  }

  /**
   * Ergebnis einer Verschiebung.
   *
   * @param ort Zielort
   * @param amEnde {@code true}, wenn der Weg an einem Gleisende ohne Nachbarn endete (Zielort liegt dort)
   */
  public record Ergebnis(Ort ort, boolean amEnde) {
  }

  private final BiFunction<Gleis, Boolean, Optional<Nachbar>> nachbarSuche;

  public Gleisweg(BiFunction<Gleis, Boolean, Optional<Nachbar>> nachbarSuche) {
    this.nachbarSuche = nachbarSuche;
  }

  /**
   * Ort um eine Strecke entlang der Gleise verschieben, ggf. über Gleisgrenzen hinweg.
   * An einem Gleisende ohne Nachbarn bleibt der Ort dort stehen.
   *
   * @param von Ausgangsort
   * @param streckeMm Strecke in mm (&gt;= 0)
   * @param inZaehlrichtung Verschiebung in Zählrichtung des Ausgangsgleises?
   * @return Ergebnis
   */
  public Ergebnis verschiebe(Ort von, long streckeMm, boolean inZaehlrichtung) {
    Gleis gleis = von.gleis();
    long abstand = von.abstand() + (inZaehlrichtung ? streckeMm : -streckeMm);
    boolean fahrzeugInZR = von.zaehlrichtung();
    boolean verschiebungInZR = inZaehlrichtung;
    boolean amEnde = false;

    for (int i = 0; i < MAX_GLEISWECHSEL; ++i) {
      int laenge = laenge(gleis);

      long ueberhang;
      if (verschiebungInZR) {
        if (abstand <= laenge) {
          break;
        }
        ueberhang = abstand - laenge;
      } else {
        if (abstand >= 0) {
          break;
        }
        ueberhang = -abstand;
      }

      Nachbar nachbar = this.nachbarSuche.apply(gleis, verschiebungInZR).orElse(null);
      if (nachbar == null) {
        abstand = verschiebungInZR ? laenge : 0;
        amEnde = true;
        break;
      }

      // Einstieg am Gleisanfang (Zählrichtung): Abstand = Überhang; am Gleisende: Länge - Überhang
      abstand = nachbar.zaehlrichtung() ? ueberhang : laenge(nachbar.gleis()) - ueberhang;
      fahrzeugInZR ^= verschiebungInZR != nachbar.zaehlrichtung();
      verschiebungInZR = nachbar.zaehlrichtung();
      gleis = nachbar.gleis();
    }

    return new Ergebnis(new Ort(gleis, abstand, fahrzeugInZR), amEnde);
  }

  /**
   * Gleise ermitteln, die ein Zug belegt.
   * <p>
   * Der Zug erstreckt sich ab der Mitte des Zugfahrzeugs {@code mmEntgegenKette} mm entgegen der Richtung der Kette
   * gezogener Fahrzeuge und {@code mmInKette} mm in Richtung der Kette. Ohne gezogene Fahrzeuge ist die Kettenrichtung
   * ohne Bedeutung, und beide Werte sind die halbe Fahrzeuglänge.
   * <p>
   * Ein Gleis zählt als belegt, wenn der Zug es mit mehr als seinem Anfangs- oder Endpunkt berührt; ein Zug, der genau
   * an einer Gleisgrenze endet, belegt das Nachbargleis nicht.
   *
   * @param mitte Mitte des Zugfahrzeugs
   * @param mmEntgegenKette Ausdehnung entgegen der Kettenrichtung in mm
   * @param mmInKette Ausdehnung in Kettenrichtung in mm
   * @param zugGegenlaeufig Flag {@code zugGegenlaeufig} des Zugfahrzeugs: die Kette liegt in Zählrichtung, wenn das
   *        Zugfahrzeug in Zählrichtung ausgerichtet ist (gleichbedeutend mit
   *        {@code FahrzeugPositionService.aktualisiereGezogene})
   * @return belegte Gleise in der Reihenfolge von Zugende (entgegen der Kette) bis zur Kettenspitze
   */
  public Set<Gleis> belegteGleise(Ort mitte, long mmEntgegenKette, long mmInKette, boolean zugGegenlaeufig) {
    Set<Gleis> belegt = new LinkedHashSet<>();

    // Anfang des Zuges bestimmen: entgegen der Kette
    boolean kettenInZR = kettenInZaehlrichtung(mitte.zaehlrichtung(), zugGegenlaeufig);
    Ort ort = verschiebe(mitte, mmEntgegenKette, !kettenInZR).ort();

    long rest = mmEntgegenKette + mmInKette;
    for (int i = 0; i < MAX_GLEISWECHSEL; ++i) {
      belegt.add(ort.gleis());

      boolean inZR = kettenInZaehlrichtung(ort.zaehlrichtung(), zugGegenlaeufig);
      int laenge = laenge(ort.gleis());
      long bisGleisende = inZR ? laenge - ort.abstand() : ort.abstand();
      if (rest <= bisGleisende) {
        break;
      }
      rest -= bisGleisende;

      Nachbar nachbar = this.nachbarSuche.apply(ort.gleis(), inZR).orElse(null);
      if (nachbar == null) {
        break;
      }
      long abstand = nachbar.zaehlrichtung() ? 0 : laenge(nachbar.gleis());
      ort = new Ort(nachbar.gleis(), abstand, ort.zaehlrichtung() ^ (inZR != nachbar.zaehlrichtung()));
    }
    return belegt;
  }

  private static boolean kettenInZaehlrichtung(boolean zugfahrzeugInZR, boolean zugGegenlaeufig) {
    return zugGegenlaeufig ? zugfahrzeugInZR : !zugfahrzeugInZR;
  }

  private static int laenge(Gleis gleis) {
    Integer laenge = gleis.getLaenge();
    return laenge == null ? 0 : laenge;
  }
}
