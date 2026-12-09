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
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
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

  // Positionskorrektur bei Besetztmeldungen: Schalter und Grenzwerte (mm)
  @ConfigProperty(name = "v5t11.fahrzeuge.korrektur.aktiv", defaultValue = "false")
  boolean korrekturAktiv;

  // Kandidaten mit größerer Korrekturdifferenz (Absolutwert) werden nicht berücksichtigt
  @ConfigProperty(name = "v5t11.fahrzeuge.korrektur.max-abstand", defaultValue = "500")
  long korrekturMaxAbstand;

  // Mindestabstand der Absolutwerte der beiden besten Kandidaten, damit der beste eindeutig ist
  @ConfigProperty(name = "v5t11.fahrzeuge.korrektur.min-differenz", defaultValue = "50")
  long korrekturMinDifferenz;

  // Thread-Sicherheit: Die Einstiegsmethoden aktualisiereAlle(), aktualisiere(Fahrzeug) und aktualisiereGezogene(String)
  // sind synchronized. Die @Transactional-Methoden, die sie aufrufen, dürfen selbst nicht synchronized sein,
  // damit Transaktion und Commit noch innerhalb des Monitors liegen.

  /**
   * Positionen aller Fahrzeuge aktualisieren.
   * Wird regelmäßig aufgerufen (Hintergrund-Aktualisierung).
   */
  @Scheduled(every = "{v5t11.fahrzeuge.positionsberechnung.intervall}", concurrentExecution = ConcurrentExecution.SKIP)
  synchronized void aktualisiereAlle() {
    // Keine Fahrspannung oder Kurzschluss -> nichts zu tun
    if (!this.statusService.isFahrbereit()) {
      return;
    }

    this.logger.trace("Hintergrund-Positionsberechnung");

    // Alle nicht-gezogenen Fahrzeuge aktualisieren. Aktualisiert die gezogenen dann auch.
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
   * Fahrzeugposition aktualisieren nach Änderung der Fahrstufe oder Fahrtrichtung.
   */
  synchronized void aktualisiere(@Observes(during = TransactionPhase.AFTER_SUCCESS) @Changed Fahrzeug fahrzeug) {
    if (fahrzeug.getZugFahrzeug() != null) {
      // Position gezogener Fahrzeuge ergibt sich aus dem Zugfahrzeug
      return;
    }

    // Zur Berechnung der verstrichenen Zeit Timestamp aus Decoder-Aktualisierung nehmen.
    Fahrzeugdecoder decoder = fahrzeug.getFahrzeugdecoder();
    if (fahrzeug.hatDecoder()) {
      this.logger.tracef("%s: fahrstufe %d/%s -> %d/%s",
          fahrzeug.getBetriebsnummer(),
          fahrzeug.getPosition().getFahrstufe(),
          fahrzeug.getPosition().isRueckwaerts() ? "rückwärts" : "vorwärts",
          decoder.getFahrstufe(),
          decoder.isRueckwaerts() ? "rückwärts" : "vorwärts");

      aktualisiere(fahrzeug.getBetriebsnummer(), decoder.getLastChangeMillis());
    }
  }

  /**
   * Position eines Fahrzeugs aktualisieren.
   * @param betriebsnummer Betriebsnummer
   * @param zeitpunkt Timestamp der Aktualisierung oder {@code &lt;=0} für aktuelle Systemzeit.
   */
  @Transactional
  void aktualisiere(String betriebsnummer, long zeitpunkt) {
    // Das Fahrzeug neu lesen, damit es managed ist.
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

    if (!fahrzeug.hatDecoder() || !decoder.isAktiv()) {
      // Ohne aktiven Decoder: Stillstand
      fahrstufe = 0;
    } else {
      // Neue Position berechnen
      bewegt = berechnePosition(fahrzeug, position, zeitpunkt);
      if (bewegt) {
        this.logger.debugf("%s: neue Position %s, %d mm, %s",
            betriebsnummer, position.getGleisId(),
            position.getAbstand(),
            position.isZaehlrichtung() ? "iZr" : "gZr");
      }

      // Werte vom Decoder in die Position übernehmen
      fahrstufe = decoder.getFahrstufe();
      rueckwaerts = decoder.isRueckwaerts();

      // Anfahren aus dem Stand: Motor läuft erst nach der Anfahrverzögerung (z. B. Anlauf-Sound)
      if (position.getFahrstufe() == 0 && fahrstufe > 0) {
        position.setBewegungAbMillis(zeitpunkt + Math.max(fahrzeug.getAnfahrverzoegerung(), 0));
      }
    }

    if (bewegt || fahrstufe != position.getFahrstufe() || rueckwaerts != position.isRueckwaerts()) {
      position.setFahrstufe(fahrstufe);
      position.setRueckwaerts(rueckwaerts);
      position.setLastChangeMillis(zeitpunkt);
      this.eventFirer.fire(position, Changed.Literal.INSTANCE);
    }

    // Falls bewegt, gezogene Fahrzeuge aktualisieren
    if (bewegt) {
      aktualisiereGezogene(fahrzeug, this.parcoursService::findNachbar);
    }
  }

  /**
   * Position aus dem bisherigen Stand (Fahrstufe, Richtung, Zeitpunkt) fortschreiben.
   * 
   * @param fahrzeug Fahrzeug
   * @param position Position, wird ggf. geändert
   * @param zeitpunkt Zeitpunkt der Berechnung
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
    long deltaMillis = deltaMillis(position.getLastChangeMillis(), this.statusService.getFahrbetriebSeitMillis(),
        position.getBewegungAbMillis(), zeitpunkt);
    if (deltaMillis > MAX_DELTA_MS) {
      // Zu große Lücke: keine Bewegung berechnen, aber Zeitbasis neu beginnen, damit das Fahrzeug nicht dauerhaft stehen bleibt
      position.setLastChangeMillis(zeitpunkt);
      return false;
    }
    if (deltaMillis <= 0) {
      return false;
    }

    // Strecke aus Geschwindigkeit und Zeit berechnen (µm/s * ms / 1000000 = mm)
    long geschwindigkeit = fahrzeug.getGeschwindigkeit(position.getFahrstufe(), position.isRueckwaerts());
    long streckeMm = geschwindigkeit * deltaMillis / 1_000_000L;
    if (streckeMm == 0) {
      return false;
    }

    return berechnePosition(position, gleis, streckeMm, frontOffset(fahrzeug), this.parcoursService::findNachbar);
  }

  /**
   * Zeitspanne bestimmen, in der sich ein Fahrzeug tatsächlich bewegt hat.
   * Sie beginnt frühestens mit der letzten Änderung, dem Beginn des Fahrbetriebs und dem Ende der Anfahrverzögerung.
   *
   * @param lastChangeMillis letzte Änderung der Position
   * @param fahrbetriebSeitMillis Beginn des aktuellen Fahrbetriebs
   * @param bewegungAbMillis Ende der Anfahrverzögerung ({@code 0}: keine)
   * @param zeitpunkt Zeitpunkt der Berechnung
   * @return Zeitspanne in ms; kann negativ sein, wenn die Bewegung noch nicht begonnen hat
   */
  static long deltaMillis(long lastChangeMillis, long fahrbetriebSeitMillis, long bewegungAbMillis, long zeitpunkt) {
    long von = Math.max(Math.max(lastChangeMillis, fahrbetriebSeitMillis), bewegungAbMillis);
    return zeitpunkt - von;
  }

  /**
   * Muss ein Zug geschoben werden, d. h. liegt die Kette gezogener Fahrzeuge in Fahrtrichtung vorn?
   */
  static boolean zugWirdGeschoben(Fahrzeug fahrzeug) {
    List<Fahrzeug> gezogene = fahrzeug.getGezogeneFahrzeuge();
    return gezogene != null && !gezogene.isEmpty()
        && fahrzeug.isZugGegenlaeufig() != fahrzeug.getPosition().isRueckwaerts();
  }

  /**
   * Abstand von der Mitte des Zugfahrzeugs bis zur Front des Zuges in Fahrtrichtung (mm).
   * Beim Ziehen bzw. Einzelfahrzeug ist das die halbe Länge des Zugfahrzeugs, beim Schieben reicht die Kette gezogener
   * Fahrzeuge bis zur Front.
   */
  static long frontOffset(Fahrzeug fahrzeug) {
    long offset = Math.max(fahrzeug.getLaenge(), 0) / 2L;
    if (zugWirdGeschoben(fahrzeug)) {
      for (Fahrzeug gezogen : fahrzeug.getGezogeneFahrzeuge()) {
        offset += Math.max(gezogen.getLaenge(), 0);
      }
    }
    return offset;
  }

  /**
   * Position um eine Strecke in Fahrtrichtung verschieben; ggf. auf Nachbargleise wechseln.
   *
   * @param position Position, wird ggf. geändert
   * @param gleis Gleis (entsprechend position.gleisId)
   * @param streckeMm Strecke im mm
   * @param nachbarSuche Funktion zur Nachbarsuche (produktiv immer parcoursService::findNachbar)
   * @return {@code true}, wenn sich die Position geändert hat
   */
  boolean berechnePosition(FahrzeugPosition position, Gleis gleis, long streckeMm,
      BiFunction<Gleis, Boolean, Optional<Nachbar>> nachbarSuche) {
    return berechnePosition(position, gleis, streckeMm, 0, nachbarSuche);
  }

  /**
   * Position um eine Strecke in Fahrtrichtung verschieben; ggf. auf Nachbargleise wechseln.
   * Am Ende eines Stumpfgleises (kein Nachbar) stoppt das Fahrzeug, sobald seine Front das Gleisende erreicht.
   *
   * @param position Position (Mitte des Zugfahrzeugs), wird ggf. geändert
   * @param gleis Gleis (entsprechend position.gleisId)
   * @param streckeMm Strecke im mm
   * @param frontOffsetMm Abstand von der Mitte des Zugfahrzeugs bis zur Front in Fahrtrichtung in mm
   * @param nachbarSuche Funktion zur Nachbarsuche (produktiv immer parcoursService::findNachbar)
   * @return {@code true}, wenn sich die Position geändert hat
   */
  boolean berechnePosition(FahrzeugPosition position, Gleis gleis, long streckeMm, long frontOffsetMm,
      BiFunction<Gleis, Boolean, Optional<Nachbar>> nachbarSuche) {
    String betriebsnummer = position.getBetriebsnummer();
    boolean inZaehlrichtung = position.isZaehlrichtung() != position.isRueckwaerts();

    // Front verschieben; an einem Gleisende ohne Nachbarn bleibt sie dort stehen
    long frontAbstand = position.getAbstand()
        + (inZaehlrichtung ? streckeMm + frontOffsetMm : -streckeMm - frontOffsetMm);
    Ziel ziel = verschiebePosition(betriebsnummer, gleis, frontAbstand, position.isZaehlrichtung(), inZaehlrichtung,
        nachbarSuche);

    // Mitte des Zugfahrzeugs aus der Front zurückrechnen (ggf. über Gleisgrenzen)
    if (frontOffsetMm > 0 && ziel.gleis() != null) {
      boolean frontInZaehlrichtung = ziel.zaehlrichtung() != position.isRueckwaerts();
      long mitte = frontInZaehlrichtung ? ziel.abstand() - frontOffsetMm : ziel.abstand() + frontOffsetMm;
      ziel = verschiebePosition(betriebsnummer, ziel.gleis(), mitte, ziel.zaehlrichtung(), !frontInZaehlrichtung,
          nachbarSuche);
    }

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
   * Länge eines Gleises in mm; unbekannte Länge zählt als 0.
   */
  private int laenge(Gleis gleis) {
    Integer laenge = gleis.getLaenge();
    if (laenge == null) {
      this.logger.warnf("Gleis %s ohne Länge, rechne mit 0", gleis.getId());
      return 0;
    }
    return laenge;
  }

  /**
   * Von einem Ausgangsgleis das Ziel einer Verschiebung berechnen.
   * {@code abstand} ist der Abstand relativ zum Beginn von {@code gleis}. 
   * Liegt dieser Abstand außerhalb des Gleises (d. h. {@code<0} oder {@code>laenge}), wird das Gleis als Ziel
   * ermittelt, auf dem der so bezeichnete Punkt liegt, ggf. über mehrere Gleisgrenzen hinweg.
   *
   * @param betriebsnummer    Betriebsnummer (wird nur für Logging benutzt)
   * @param gleis             Ausgangsgleis
   * @param abstand           Abstand relativ zum Anfang von {@code gleis}
   * @param fahrzeugInZR      Orientierung des Fahrzeugs im Ausgangsgleis
   * @param verschiebungInZR  Richtung, in der der Überhang abgetragen wird
   */
  Ziel verschiebePosition(String betriebsnummer, Gleis gleis, long abstand, boolean fahrzeugInZR,
      boolean verschiebungInZR,
      BiFunction<Gleis, Boolean, Optional<Nachbar>> nachbarSuche) {
    // Iterativ Wechsel auf neue Gleise abarbeiten, bis der gewünschte Abstand erreicht ist
    for (int i = 0; i < MAX_GLEISWECHSEL; ++i) {
      int laenge = laenge(gleis);

      // Wenn Abstand im Gleis liegt, sind wir fertig.
      // Sonst ist noch ein Rest abzuarbeiten.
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

      // Nachbargleis ermitteln
      Nachbar nachbar = nachbarSuche.apply(gleis, verschiebungInZR).orElse(null);
      if (nachbar == null) {
        this.logger.warnf("%s: Ende von %s erreicht", betriebsnummer, gleis.getId());
        abstand = verschiebungInZR ? laenge : 0;
        break;
      }

      // Einstieg am Gleisanfang (Zählrichtung): Abstand = Überhang; am Gleisende: Länge - Überhang
      abstand = nachbar.zaehlrichtung() ? ueberhang : laenge(nachbar.gleis()) - ueberhang;
      fahrzeugInZR ^= verschiebungInZR != nachbar.zaehlrichtung();
      verschiebungInZR = nachbar.zaehlrichtung();
      gleis = nachbar.gleis();
    }

    return new Ziel(gleis, abstand, fahrzeugInZR);
  }

  /**
   * Auslösendes Fahrzeug einer Besetztmeldung samt Korrekturdifferenz.
   *
   * @param fahrzeug    Fahrzeug, dessen Front die Meldung wahrscheinlich ausgelöst hat
   * @param zugFahrzeug Zugfahrzeug, falls {@code fahrzeug} ein gezogenes Fahrzeug ist, sonst {@code null}
   * @param kd          Korrekturdifferenz in mm (Soll-Frontposition minus berechnete Frontposition),
   *                    bezogen auf die Zählrichtung des Gleises von {@code fahrzeug}
   * @param kdFahrt     Korrekturdifferenz in mm bezogen auf die Fahrtrichtung (positiv: Fahrzeug muss weiter nach vorn)
   */
  record Kandidat(Fahrzeug fahrzeug, Fahrzeug zugFahrzeug, long kd, long kdFahrt) {
    String getDescription() {
      return this.zugFahrzeug() != null
          ? String.format("%s (%s), kd=%d mm",
              this.fahrzeug().getBetriebsnummer(), this.zugFahrzeug().getBetriebsnummer(), this.kd())
          : String.format("%s, kd=%d mm", this.fahrzeug().getBetriebsnummer(), this.kd());
    }
  }

  /**
   * Reaktion auf Gleisänderungen: bei Besetztmeldung das auslösende Fahrzeug suchen und loggen.
   */
  synchronized void gleisChanged(@ObservesAsync @Changed Gleis gleis) {
    if (!gleis.isBesetzt() || !this.statusService.isFahrbereit()) {
      return;
    }

    try {
      List<Kandidat> kandidaten = findeAusloeser(gleis,
          this.fahrzeugRepository.findOhneZugFahrzeugSortedByBetriebsnummer(),
          this.parcoursService::findNachbar, this.parcoursService::findGleisById);
      if (this.logger.isDebugEnabled()) {
        this.logger.debugf("Kandidaten für Besetztmeldung Gleis %s:", gleis.getId());
        for (Kandidat k : kandidaten) {
          this.logger.debugf("  " + k.getDescription());
        }
      }

      Optional<Kandidat> auswahl = waehleKorrekturKandidat(kandidaten, this.korrekturMaxAbstand, this.korrekturMinDifferenz);
      if (auswahl.isEmpty()) {
        this.logger.debugf("Gleis %s: keine Positionskorrektur (kein eindeutiger Kandidat)", gleis.getId());
      } else if (this.korrekturAktiv) {
        this.logger.debugf("Gleis %s: Positionskorrektur für %s", gleis.getId(), auswahl.get().getDescription());
        korrigierePosition(auswahl.get());
      } else {
        this.logger.debugf("Gleis %s: Positionskorrektur für %s (inaktiv)", gleis.getId(), auswahl.get().getDescription());
      }
    } catch (Exception e) {
      this.logger.errorf(e, "Fehler bei der Suche nach dem Auslöser der Besetztmeldung für Gleis %s", gleis.getId());
    }
  }

  /**
   * Kandidaten auswählen, dessen Position korrigiert werden soll.
   * <ul>
   * <li>Kandidaten mit zu großer Korrekturdifferenz (Absolutwert über {@code maxAbstand}) entfallen.
   * <li>Bleibt nur einer übrig, wird er gewählt.
   * <li>Bleiben mehrere übrig, wird der mit der kleinsten Korrekturdifferenz gewählt, aber nur, wenn der Abstand der
   * Absolutwerte zum zweitbesten mindestens {@code minDifferenz} beträgt.
   * </ul>
   */
  static Optional<Kandidat> waehleKorrekturKandidat(List<Kandidat> kandidaten, long maxAbstand, long minDifferenz) {
    List<Kandidat> naheKandidaten = kandidaten.stream()
        .filter(k -> Math.abs(k.kd()) <= maxAbstand)
        .sorted(Comparator.comparingLong(k -> Math.abs(k.kd())))
        .toList();
    if (naheKandidaten.isEmpty()) {
      return Optional.empty();
    }
    if (naheKandidaten.size() == 1) {
      return Optional.of(naheKandidaten.get(0));
    }
    long differenz = Math.abs(naheKandidaten.get(1).kd()) - Math.abs(naheKandidaten.get(0).kd());
    return differenz < minDifferenz ? Optional.empty() : Optional.of(naheKandidaten.get(0));
  }

  /**
   * Position des Einzel- bzw. Zugfahrzeugs eines Kandidaten um dessen Korrekturdifferenz ändern und die gezogenen
   * Fahrzeuge nachführen.
   */
  @Transactional
  void korrigierePosition(Kandidat kandidat) {
    Fahrzeug ziel = kandidat.zugFahrzeug() != null ? kandidat.zugFahrzeug() : kandidat.fahrzeug();
    // Neu lesen, damit das Fahrzeug managed ist
    Fahrzeug fahrzeug = this.fahrzeugRepository.findById(ziel.getBetriebsnummer()).orElse(null);
    if (fahrzeug == null) {
      return;
    }

    FahrzeugPosition position = fahrzeug.getPosition();
    if (korrigiere(position, kandidat.kdFahrt(), this.parcoursService::findNachbar, this.parcoursService::findGleisById)) {
      position.setLastChangeMillis(System.currentTimeMillis());
      this.eventFirer.fire(position, Changed.Literal.INSTANCE);
      aktualisiereGezogene(fahrzeug, this.parcoursService::findNachbar);
    }
  }

  /**
   * Position entlang der Fahrtrichtung um {@code kdFahrt} mm verschieben (negativ: entgegen der Fahrtrichtung).
   *
   * @return {@code true}, wenn sich die Position geändert hat
   */
  boolean korrigiere(FahrzeugPosition position, long kdFahrt,
      BiFunction<Gleis, Boolean, Optional<Nachbar>> nachbarSuche,
      Function<BereichselementId, Optional<Gleis>> gleisSuche) {
    if (kdFahrt == 0 || position.getGleisId() == null) {
      return false;
    }
    Gleis gleis = gleisSuche.apply(position.getGleisId()).orElse(null);
    if (gleis == null) {
      this.logger.warnf("%s: Gleis %s unbekannt, keine Positionskorrektur", position.getBetriebsnummer(), position.getGleisId());
      return false;
    }

    boolean fahrtInZaehlrichtung = position.isZaehlrichtung() != position.isRueckwaerts();
    boolean verschiebungInZaehlrichtung = (kdFahrt > 0) == fahrtInZaehlrichtung;
    long strecke = Math.abs(kdFahrt);
    long abstand = position.getAbstand() + (verschiebungInZaehlrichtung ? strecke : -strecke);
    Ziel ziel = verschiebePosition(position.getBetriebsnummer(), gleis, abstand, position.isZaehlrichtung(),
        verschiebungInZaehlrichtung, nachbarSuche);
    return uebernehme(position, ziel);
  }

  /**
   * Fahrzeuge suchen, die die Besetztmeldung des Gleises {@code g} wahrscheinlich ausgelöst haben.
   *
   * @param g         neu besetztes Gleis
   * @param fahrzeuge Einzel- und Zugfahrzeuge (keine gezogenen Fahrzeuge)
   */
  List<Kandidat> findeAusloeser(Gleis g, Collection<Fahrzeug> fahrzeuge,
      BiFunction<Gleis, Boolean, Optional<Nachbar>> nachbarSuche,
      Function<BereichselementId, Optional<Gleis>> gleisSuche) {
    // Nachbarn ermitteln
    Nachbar vor = nachbarSuche.apply(g, false).orElse(null);
    Nachbar nach = nachbarSuche.apply(g, true).orElse(null);
    this.logger.tracef("g=%s, vor=%s, nach=%s",
        g.getId(),
        vor != null ? vor.gleis().getId() : null,
        nach != null ? nach.gleis().getId() : null);

    // Kandidaten suchen
    List<Kandidat> ergebnis = new ArrayList<>();
    for (Fahrzeug f : fahrzeuge) {
      FahrzeugPosition fPosition = f.getPosition();
      Fahrzeugdecoder decoder = f.getFahrzeugdecoder();

      // Fahrzeuge ohne Position, ohne Decoder oder ohne Bewegung nicht betrachten
      if (fPosition == null || !f.hatDecoder() || !decoder.isAktiv() || fPosition.getFahrstufe() == 0) {
        continue;
      }

      // Auslösendes Fahrzeug: Einzelfahrzeug bzw. Zugfahrzeug (Ziehen) oder letzter Wagen (Schieben)
      Fahrzeug aFz = f;
      Fahrzeug zFz = null;
      if (zugWirdGeschoben(f)) {
        aFz = f.getGezogeneFahrzeuge().get(f.getGezogeneFahrzeuge().size() - 1);
        zFz = f;
      }

      this.logger.tracef("aFz=%s, zFz=%s", aFz.getBetriebsnummer(), zFz == null ? null : zFz.getBetriebsnummer());

      FahrzeugPosition aFzPos = aFz.getPosition();
      this.logger.tracef("aFzPos=%s", aFzPos);
      if (aFzPos == null || aFzPos.getGleisId() == null) {
        continue;
      }

      // Fahrtrichtung bezogen auf die Zählrichtung des Gleises, auf dem f vermutet wird
      boolean aFzInZaehlrichtung = aFzPos.isZaehlrichtung() != fPosition.isRueckwaerts();
      long aFzFront = aFzPos.getAbstand() + (aFzInZaehlrichtung ? 1 : -1) * (aFz.getLaenge() / 2L);

      Gleis aFzGleis = gleisSuche.apply(aFzPos.getGleisId()).orElse(null);
      this.logger.tracef("aFzGleis=%s", aFzGleis);
      if (aFzGleis == null) {
        continue;
      }

      Long soll = null;
      if (aFzPos.getGleisId().equals(g.getId())) {
        this.logger.tracef("aFz liegt auf Gleis %s", g.getId());
        // Front liegt (soll) am Gleisanfang bzw. -ende, je nach Fahrtrichtung
        if (aFzInZaehlrichtung) {
          soll = 0L;
        } else if (g.getLaenge() != null) {
          soll = (long) g.getLaenge();
        }
      } else {
        boolean aufNachbar = false;
        if (kommtAuf(aFzPos, vor, aFzInZaehlrichtung)) {
          aufNachbar = true;
          this.logger.tracef("aFz kommt von Gleis %s auf Gleis %s", vor.gleis().getId(), g.getId());
        } else if (kommtAuf(aFzPos, nach, aFzInZaehlrichtung)) {
          aufNachbar = true;
          this.logger.tracef("aFz kommt von Gleis %s auf Gleis %s", nach.gleis().getId(), g.getId());
        }
        if (!aufNachbar) {
          this.logger.tracef("aFz kommt nicht auf Gleis %s", g.getId());
          continue;
        }

        // Front liegt (soll) am Ende des Gleises, das an g grenzt
        if (!aFzInZaehlrichtung) {
          soll = 0L;
        } else if (aFzGleis.getLaenge() != null) {
          soll = (long) aFzGleis.getLaenge();
        }
      }

      if (soll == null) {
        this.logger.warnf("%s: Gleis ohne Länge, keine Korrekturdifferenz berechenbar", aFz.getBetriebsnummer());
        continue;
      }

      long kd = soll - aFzFront;
      ergebnis.add(new Kandidat(aFz, zFz, kd, aFzInZaehlrichtung ? kd : -kd));
    }
    return ergebnis;
  }

  /**
   * Fährt ein Fahrzeug auf dem Nachbargleis in Richtung des Ausgangsgleises?
   * {@code Nachbar.zaehlrichtung} beschreibt die Durchfahrrichtung beim Wegfahren vom Ausgangsgleis; Annäherung ist die Gegenrichtung.
   */
  private static boolean kommtAuf(FahrzeugPosition position, Nachbar nachbar, boolean inZaehlrichtung) {
    return nachbar != null
        && nachbar.gleis().getId().equals(position.getGleisId())
        && inZaehlrichtung == !nachbar.zaehlrichtung();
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
        ziel = verschiebePosition(gezogen.getBetriebsnummer(), zugGleis, abstand, zugZaehlrichtung,
            kettenInZaehlrichtung, nachbarSuche);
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
