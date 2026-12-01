package de.gedoplan.v5t11.fahrzeuge.service;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeug;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeugdecoder;
import de.gedoplan.v5t11.fahrzeuge.persistence.FahrzeugRepository;
import de.gedoplan.v5t11.fahrzeuge.service.ParcoursService.Nachbar;
import de.gedoplan.v5t11.util.cdi.Changed;
import de.gedoplan.v5t11.util.cdi.EventFirer;
import io.quarkus.scheduler.Scheduled;
import io.quarkus.scheduler.Scheduled.ConcurrentExecution;
import java.util.Optional;
import java.util.function.BiFunction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

/**
 * Verfolgung der Fahrzeugpositionen.
 */
@ApplicationScoped
public class FahrzeugPositionService {

  // Maximale Zeitspanne seit der letzten Änderung, für die noch eine Bewegung berechnet wird
  static final long MAX_DELTA_MS = 10_000L;

  // Schutz gegen Endlosschleifen bei fehlerhaften Gleisdaten
  private static final int MAX_GLEISWECHSEL = 100;

  @Inject
  FahrzeugRepository fahrzeugRepository;

  @Inject
  ParcoursService parcoursService;

  @Inject
  StatusService statusService;

  @Inject
  EventFirer eventFirer;

  @Inject
  Logger logger;

  // Thread-Sicherheit: Die Einstiegsmethoden aktualisiereAlle(), aktualisiere(Fahrzeug) und aktualisiereGezogene(String)
  // sind synchronized. Die @Transactional-Methoden, die sie aufrufen, dürfen selbst nicht synchronized sein,
  // damit Transaktion und Commit noch innerhalb des Monitors liegen.

  /**
   * Alle nicht gezogenen Fahrzeuge aktualisieren.
   */
  @Scheduled(every = "{v5t11.fahrzeuge.positionsberechnung.intervall}", concurrentExecution = ConcurrentExecution.SKIP)
  synchronized void aktualisiereAlle() {
    if (!this.statusService.isFahrbereit()) {
      return;
    }

    for (Fahrzeug fahrzeug : this.fahrzeugRepository.findOhneZugFahrzeugSortedByBetriebsnummer()) {
      String betriebsnummer = fahrzeug.getBetriebsnummer();
      try {
        aktualisiere(betriebsnummer, -1L);
      } catch (Exception e) {
        this.logger.errorf(e, "Fehler bei der Positionsberechnung für Fahrzeug %s", betriebsnummer);
      }
    }
  }

  /**
   * Reaktion auf Änderungen eines Fahrzeugs (z. B. Fahrstufe oder Fahrtrichtung).
   */
  synchronized void aktualisiere(@Observes(during = TransactionPhase.AFTER_SUCCESS) @Changed Fahrzeug fahrzeug) {
    if (fahrzeug.getZugFahrzeug() != null) {
      // Position gezogener Fahrzeuge ergibt sich aus dem Zugfahrzeug
      return;
    }

    Fahrzeugdecoder decoder = fahrzeug.getFahrzeugdecoder();
    if (decoder != null) {
      aktualisiere(fahrzeug.getBetriebsnummer(), decoder.getLastChangeMillis());
    }
  }

  /**
   * Position eines Fahrzeugs aktualisieren.
   * Das Fahrzeug wird neu gelesen, damit es managed ist.
   */
  @Transactional
  void aktualisiere(String betriebsnummer, long zeitpunkt) {
    Fahrzeug fahrzeug = this.fahrzeugRepository.findById(betriebsnummer).orElse(null);
    if (fahrzeug == null) {
      return;
    }

    FahrzeugPosition position = fahrzeug.getPosition();
    Fahrzeugdecoder decoder = fahrzeug.getFahrzeugdecoder();

    int fahrstufe = position.getFahrstufe();
    boolean rueckwaerts = position.isRueckwaerts();

    boolean bewegt = false;

    if (zeitpunkt <= 0L) {
      zeitpunkt = System.currentTimeMillis();
    }
    if (zeitpunkt < position.getLastChangeMillis()) {
      // Meldung ist älter als die Zeitbasis der Position (z. B. Scheduler war schneller):
      // Zustand trotzdem übernehmen, aber keine negative Strecke berechnen
      zeitpunkt = position.getLastChangeMillis();
    }

    if (decoder == null || !decoder.isAktiv()) {
      fahrstufe = 0;
    } else {
      if (fahrstufe != 0) {
        this.logger.debugf("%s: Fahrstufe %d, %s",
            betriebsnummer,
            position.getFahrstufe(),
            position.isRueckwaerts() ? "rückwärts" : "vorwärts");
      }

      bewegt = berechnePosition(fahrzeug, position, zeitpunkt);
      if (bewegt) {
        this.logger.debugf("%s: %s, %d mm, %s",
            betriebsnummer, position.getGleisId(),
            position.getAbstand(),
            position.isZaehlrichtung() ? "in Zählrichtung" : "gegen Zählrichtung");
      }
      
      fahrstufe = decoder.getFahrstufe();
      rueckwaerts = decoder.isRueckwaerts();
    }

    if (bewegt || fahrstufe != position.getFahrstufe() || rueckwaerts != position.isRueckwaerts()) {
      position.setFahrstufe(fahrstufe);
      position.setRueckwaerts(rueckwaerts);
      position.setLastChangeMillis(zeitpunkt);
      this.eventFirer.fire(position, Changed.Literal.INSTANCE);
    }

    if (bewegt) {
      aktualisiereGezogene(fahrzeug, this.parcoursService::findNachbar);
    }
  }

  /**
   * Position aus dem bisherigen Stand (Fahrstufe, Richtung, Zeitpunkt) fortschreiben.
   *
   * @return {@code true}, wenn sich die Position geändert hat
   */
  private boolean berechnePosition(Fahrzeug fahrzeug, FahrzeugPosition position, long zeitpunkt) {
    if (position.getFahrstufe() == 0 || position.getLastChangeMillis() <= 0) {
      return false;
    }

    if (!this.statusService.isFahrbereit()) {
      // Ohne Gleisspannung bzw. bei Kurzschluss bewegt sich nichts
      return false;
    }

    if (position.getGleisId() == null) {
      this.logger.warnf("%s: Position unbekannt", fahrzeug.getBetriebsnummer());
      return false;
    }

    Gleis gleis = this.parcoursService.findGleisById(position.getGleisId()).orElse(null);
    if (gleis == null) {
      this.logger.warnf("%s: Gleis %s unbekannt", fahrzeug.getBetriebsnummer(), position.getGleisId());
      return false;
    }

    // Zeiten, in denen kein Fahrbetrieb möglich war (Gleisspannung aus, Kurzschluss), zählen nicht
    long von = Math.max(position.getLastChangeMillis(), this.statusService.getFahrbetriebSeitMillis());
    long deltaMillis = zeitpunkt - von;
    if (deltaMillis > MAX_DELTA_MS) {
      // Zu große Lücke: keine Bewegung berechnen, aber Zeitbasis neu beginnen, damit das Fahrzeug nicht dauerhaft stehen bleibt
      position.setLastChangeMillis(zeitpunkt);
      return false;
    }
    if (deltaMillis <= 0) {
      return false;
    }

    // µm/s * ms / 1000000 = mm; erst multiplizieren, dann dividieren
    long geschwindigkeit = fahrzeug.getGeschwindigkeit(position.getFahrstufe(), position.isRueckwaerts());
    long streckeMm = geschwindigkeit * deltaMillis / 1_000_000L;
    if (streckeMm == 0) {
      return false;
    }

    return bewege(position, gleis, streckeMm, this.parcoursService::findNachbar);
  }

  /**
   * Position um eine Strecke in Fahrtrichtung verschieben; ggf. auf Nachbargleise wechseln.
   *
   * @return {@code true}, wenn sich die Position geändert hat
   */
  boolean bewege(FahrzeugPosition position, Gleis gleis, long streckeMm,
      BiFunction<Gleis, Boolean, Optional<Nachbar>> nachbarSuche) {
    boolean inZaehlrichtung = position.isZaehlrichtung() != position.isRueckwaerts();
    long abstand = inZaehlrichtung ? position.getAbstand() + streckeMm : position.getAbstand() - streckeMm;

    Ziel ziel = verschiebe(position.getBetriebsnummer(), gleis, abstand, position.isZaehlrichtung(), inZaehlrichtung,
        false,
        nachbarSuche);

    return uebernehme(position, ziel);
  }

  /**
   * Ergebnis einer Verschiebung entlang der Gleise.
   *
   * @param gleis         Zielgleis ({@code null} = unbekannt)
   * @param abstand       Abstand im Zielgleis
   * @param zaehlrichtung Orientierung des Fahrzeugs im Zielgleis
   */
  record Ziel(Gleis gleis, long abstand, boolean zaehlrichtung) {
  }

  private boolean uebernehme(FahrzeugPosition position, Ziel ziel) {
    if (ziel.gleis() == null) {
      if (position.getGleisId() == null) {
        return false;
      }
      position.setGleisId(null);
      return true;
    }

    boolean geaendert = !ziel.gleis().getId().equals(position.getGleisId())
        || (int) ziel.abstand() != position.getAbstand()
        || ziel.zaehlrichtung() != position.isZaehlrichtung();
    if (geaendert) {
      position.setGleisId(ziel.gleis().getId());
      position.setAbstand((int) ziel.abstand());
      position.setZaehlrichtung(ziel.zaehlrichtung());
    }
    return geaendert;
  }

  /**
   * Von einem (ggf. außerhalb des Gleises liegenden) Abstand aus auf das passende Gleis wechseln.
   *
   * @param abstand           Abstand relativ zum Anfang von {@code gleis}; darf außerhalb von 0..Länge liegen
   * @param zaehlrichtung     Orientierung des Fahrzeugs im Ausgangsgleis
   * @param inZaehlrichtung   Richtung, in der der Überhang abgetragen wird
   * @param laengeErforderlich bei {@code true} ist ein Gleis ohne Länge ein Fehler (Ziel unbekannt)
   */
  Ziel verschiebe(String betriebsnummer, Gleis gleis, long abstand, boolean zaehlrichtung, boolean inZaehlrichtung,
      boolean laengeErforderlich, BiFunction<Gleis, Boolean, Optional<Nachbar>> nachbarSuche) {
    for (int i = 0; i < MAX_GLEISWECHSEL; ++i) {
      Integer laenge = gleis.getLaenge();
      if (laenge == null && laengeErforderlich) {
        this.logger.errorf("%s: Gleis %s ohne Länge", betriebsnummer, gleis.getId());
        return new Ziel(null, 0, zaehlrichtung);
      }

      long ueberhang;
      if (inZaehlrichtung) {
        if (laenge == null || abstand <= laenge) {
          break;
        }
        ueberhang = abstand - laenge;
      } else {
        if (abstand >= 0) {
          break;
        }
        ueberhang = -abstand;
      }

      Nachbar nachbar = nachbarSuche.apply(gleis, inZaehlrichtung).orElse(null);
      Integer nachbarLaenge = nachbar == null ? null : nachbar.gleis().getLaenge();
      if (nachbar != null && !nachbar.zaehlrichtung() && nachbarLaenge == null && laengeErforderlich) {
        this.logger.errorf("%s: Gleis %s ohne Länge", betriebsnummer, nachbar.gleis().getId());
        return new Ziel(null, 0, zaehlrichtung);
      }
      if (nachbar == null || (!nachbar.zaehlrichtung() && nachbarLaenge == null)) {
        this.logger.warnf("%s: Ende von %s erreicht", betriebsnummer, gleis.getId());
        abstand = inZaehlrichtung ? laenge : 0;
        break;
      }

      abstand = nachbar.zaehlrichtung() ? ueberhang : nachbarLaenge - ueberhang;
      zaehlrichtung ^= inZaehlrichtung != nachbar.zaehlrichtung();
      inZaehlrichtung = nachbar.zaehlrichtung();
      gleis = nachbar.gleis();
    }

    return new Ziel(gleis, abstand, zaehlrichtung);
  }

  /**
   * Positionen der gezogenen Fahrzeuge eines Zugfahrzeugs aus dessen Position neu berechnen.
   */
  public synchronized void aktualisiereGezogene(String betriebsnummer) {
    aktualisiereGezogeneTransaktional(betriebsnummer);
  }

  /**
   * Zugfahrzeug neu lesen (managed) und die Positionen seiner gezogenen Fahrzeuge in einer Transaktion berechnen.
   */
  @Transactional
  void aktualisiereGezogeneTransaktional(String betriebsnummer) {
    Fahrzeug zug = this.fahrzeugRepository.findById(betriebsnummer).orElse(null);
    if (zug != null) {
      aktualisiereGezogene(zug, this.parcoursService::findNachbar);
    }
  }

  /**
   * Positionen der gezogenen Fahrzeuge berechnen (siehe {@link #aktualisiereGezogene(String)}).
   * Die Kette liegt hinten am Zugfahrzeug, wenn {@code zugGegenlaeufig} nicht gesetzt ist, sonst vorne.
   * Die Fahrtrichtung (ziehen/schieben) spielt keine Rolle.
  */
  void aktualisiereGezogene(Fahrzeug zug, BiFunction<Gleis, Boolean, Optional<Nachbar>> nachbarSuche) {
    if (zug.getGezogeneFahrzeuge() == null || zug.getGezogeneFahrzeuge().isEmpty()) {
      return;
    }

    FahrzeugPosition zugPosition = zug.getPosition();
    Gleis zugGleis = zugPosition.getGleisId() == null
        ? null
        : this.parcoursService.findGleisById(zugPosition.getGleisId()).orElse(null);
    if (zugGleis == null && zugPosition.getGleisId() != null) {
      this.logger.warnf("%s: Gleis %s unbekannt", zug.getBetriebsnummer(), zugPosition.getGleisId());
    }

    boolean zugZaehlrichtung = zugPosition.isZaehlrichtung();
    // Richtung der Kette ab dem Zugfahrzeug (in Zählrichtung?)
    boolean kettenInZaehlrichtung = zug.isZugGegenlaeufig() ? zugZaehlrichtung : !zugZaehlrichtung;

    long summeLaengen = zug.getLaenge(); // Länge Zugfahrzeug + 2 * Längen davor liegender gezogener (s. u.)
    boolean unbekannt = zugGleis == null;

    for (Fahrzeug gezogen : zug.getGezogeneFahrzeuge()) {
      long laenge = Math.max(gezogen.getLaenge(), 0);
      long s = (summeLaengen + laenge) / 2;
      summeLaengen += 2 * laenge;

      FahrzeugPosition position = gezogen.getPosition();
      Ziel ziel;
      if (unbekannt) {
        ziel = new Ziel(null, 0, zugZaehlrichtung);
      } else {
        long abstand = kettenInZaehlrichtung ? zugPosition.getAbstand() + s : zugPosition.getAbstand() - s;
        ziel = verschiebe(gezogen.getBetriebsnummer(), zugGleis, abstand, zugZaehlrichtung, kettenInZaehlrichtung, true,
            nachbarSuche);
        if (ziel.gleis() == null) {
          // Alle weiter hinten liegenden Fahrzeuge ebenfalls unbekannt
          unbekannt = true;
        }
      }

      if (uebernehme(position, ziel)) {
        position.setLastChangeMillis(System.currentTimeMillis());
        this.eventFirer.fire(position, Changed.Literal.INSTANCE);
      }
    }
  }
}
