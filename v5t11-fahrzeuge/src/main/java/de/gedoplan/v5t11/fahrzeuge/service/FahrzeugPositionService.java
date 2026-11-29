package de.gedoplan.v5t11.fahrzeuge.service;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeug;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeugdecoder;
import de.gedoplan.v5t11.fahrzeuge.persistence.FahrzeugRepository;
import io.quarkus.scheduler.Scheduled;
import io.quarkus.scheduler.Scheduled.ConcurrentExecution;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

/**
 * Verfolgung der Fahrzeugpositionen.
 */
@ApplicationScoped
public class FahrzeugPositionService {

  @Inject
  FahrzeugRepository fahrzeugRepository;

  @Inject
  Logger logger;

  /**
   * Alle nicht gezogenen Fahrzeuge aktualisieren.
   */
  @Scheduled(every = "{v5t11.fahrzeuge.positionsberechnung.intervall}", concurrentExecution = ConcurrentExecution.SKIP)
  void aktualisiereAlle() {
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

    int fahrstufe = position.getFahrstufe();
    boolean rueckwaerts = position.isRueckwaerts();

    if (decoder == null || !decoder.isAktiv()) {
      fahrstufe = 0;
    } else {
      this.logger.debugf("Fahrzeug %s aktiv: Fahrstufe %d, %s", betriebsnummer, decoder.getFahrstufe(),
          decoder.isRueckwaerts() ? "rückwärts" : "vorwärts");
      fahrstufe = decoder.getFahrstufe();
      rueckwaerts = decoder.isRueckwaerts();
    }

    if (fahrstufe != position.getFahrstufe() || rueckwaerts != position.isRueckwaerts()) {
      position.setFahrstufe(fahrstufe);
      position.setRueckwaerts(rueckwaerts);
      position.setLastChangeMillis(System.currentTimeMillis());
    }
  }
}
