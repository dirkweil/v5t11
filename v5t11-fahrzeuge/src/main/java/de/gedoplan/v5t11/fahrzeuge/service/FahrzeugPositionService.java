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

  /**
   * Alle nicht gezogenen Fahrzeuge aktualisieren.
   */
  @Scheduled(every = "{v5t11.fahrzeuge.positionsberechnung.intervall}", concurrentExecution = ConcurrentExecution.SKIP)
  void aktualisiereAlle() {
    if (!this.statusService.isFahrbereit()) {
      return;
    }

    for (Fahrzeug fahrzeug : this.fahrzeugRepository.findOhneZugFahrzeugSortedByBetriebsnummer()) {
      String betriebsnummer = fahrzeug.getBetriebsnummer();
      try {
        aktualisiere(betriebsnummer);
      } catch (Exception e) {
        this.logger.errorf(e, "Fehler bei der Positionsberechnung für Fahrzeug %s", betriebsnummer);
      }
    }
  }

  /**
   * Position eines Fahrzeugs aktualisieren.
   * Das Fahrzeug wird neu gelesen, damit es managed ist.
   */
  @Transactional
  void aktualisiere(String betriebsnummer) {
    Fahrzeug fahrzeug = this.fahrzeugRepository.findById(betriebsnummer).orElse(null);
    if (fahrzeug == null) {
      return;
    }

    FahrzeugPosition position = fahrzeug.getPosition();
    Fahrzeugdecoder decoder = fahrzeug.getFahrzeugdecoder();

    long now = System.currentTimeMillis();

    boolean bewegt = false;
    int fahrstufe = position.getFahrstufe();
    boolean rueckwaerts = position.isRueckwaerts();

    if (decoder == null || !decoder.isAktiv()) {
      fahrstufe = 0;
    } else {
      this.logger.debugf("%s: Fahrstufe %d, %s", betriebsnummer, decoder.getFahrstufe(),
          decoder.isRueckwaerts() ? "rückwärts" : "vorwärts");
      bewegt = berechnePosition(fahrzeug, position, now);
      if (bewegt) {
        this.logger.debugf("%s: %s, %d mm, %s", betriebsnummer, position.getGleisId(),
            position.getAbstand(), position.isZaehlrichtung() ? "in Zählrichtung" : "gegen Zählrichtung");
      }
      fahrstufe = decoder.getFahrstufe();
      rueckwaerts = decoder.isRueckwaerts();
    }

    if (bewegt || fahrstufe != position.getFahrstufe() || rueckwaerts != position.isRueckwaerts()) {
      position.setFahrstufe(fahrstufe);
      position.setRueckwaerts(rueckwaerts);
      position.setLastChangeMillis(now);
      this.eventFirer.fire(position, Changed.Literal.INSTANCE);
    }
  }

  /**
   * Position aus dem bisherigen Stand (Fahrstufe, Richtung, Zeitpunkt) fortschreiben.
   *
   * @return {@code true}, wenn sich die Position geändert hat
   */
  private boolean berechnePosition(Fahrzeug fahrzeug, FahrzeugPosition position, long now) {
    if (position.getFahrstufe() == 0 || position.getLastChangeMillis() <= 0) {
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
    long deltaMillis = now - von;
    if (deltaMillis > MAX_DELTA_MS) {
      // Zu große Lücke: keine Bewegung berechnen, aber Zeitbasis neu beginnen, damit das Fahrzeug nicht dauerhaft stehen bleibt
      position.setLastChangeMillis(now);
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
    boolean zaehlrichtung = position.isZaehlrichtung();
    boolean inZaehlrichtung = zaehlrichtung != position.isRueckwaerts();
    long abstand = inZaehlrichtung ? position.getAbstand() + streckeMm : position.getAbstand() - streckeMm;

    for (int i = 0; i < MAX_GLEISWECHSEL; ++i) {
      Integer laenge = gleis.getLaenge();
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
      if (nachbar == null || (!nachbar.zaehlrichtung() && nachbarLaenge == null)) {
        this.logger.warnf("%s: Ende von %s erreicht", position.getBetriebsnummer(), gleis.getId());
        abstand = inZaehlrichtung ? laenge : 0;
        break;
      }

      abstand = nachbar.zaehlrichtung() ? ueberhang : nachbarLaenge - ueberhang;
      zaehlrichtung ^= inZaehlrichtung != nachbar.zaehlrichtung();
      inZaehlrichtung = nachbar.zaehlrichtung();
      gleis = nachbar.gleis();
    }

    boolean geaendert = !gleis.getId().equals(position.getGleisId())
        || (int) abstand != position.getAbstand()
        || zaehlrichtung != position.isZaehlrichtung();
    if (geaendert) {
      position.setGleisId(gleis.getId());
      position.setAbstand((int) abstand);
      position.setZaehlrichtung(zaehlrichtung);
    }
    return geaendert;
  }
}
