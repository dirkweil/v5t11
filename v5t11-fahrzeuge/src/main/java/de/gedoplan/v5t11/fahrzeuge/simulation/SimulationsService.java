package de.gedoplan.v5t11.fahrzeuge.simulation;

import de.gedoplan.v5t11.fahrzeuge.gateway.StatusGateway;
import de.gedoplan.v5t11.fahrzeuge.persistence.FahrzeugRepository;
import de.gedoplan.v5t11.fahrzeuge.service.ParcoursService;
import de.gedoplan.v5t11.fahrzeuge.service.StatusService;

import java.util.ArrayList;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;

import io.quarkus.scheduler.Scheduled;
import io.quarkus.scheduler.Scheduled.ConcurrentExecution;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;

/**
 * Fahrzeugsimulation für den Betrieb ohne echte Modellbahn.
 * <p>
 * Die Simulation führt die "wahre" Position der Fahrzeuge (siehe {@link SimulationsEngine}) und meldet die damit
 * belegten Gleise in jedem Takt an v5t11-status. Dort kann das nur funktionieren, wenn keine echte Zentrale
 * angeschlossen ist ({@code v5t11.portName=none}); andernfalls schaltet sich die Simulation ab.
 * <p>
 * Eingeschaltet wird sie mit {@code v5t11.fahrzeuge.simulation.aktiv=true}. Die Gleisspannung schaltet der Nutzer ein;
 * ohne sie stehen alle Fahrzeuge.
 */
@ApplicationScoped
public class SimulationsService {

  // Mindestabstand zwischen zwei gleichartigen Warnungen im Log
  private static final long WARN_INTERVALL_MS = 60_000L;

  @ConfigProperty(name = "v5t11.fahrzeuge.simulation.aktiv", defaultValue = "false")
  boolean aktiv;

  // Gleiche Einstellung wie im FahrzeugPositionService, damit beide mit denselben Parametern rechnen
  @ConfigProperty(name = "v5t11.fahrzeuge.abv.sekunden-pro-einheit", defaultValue = "1.0")
  double abvSekundenProEinheit;

  @Inject
  FahrzeugRepository fahrzeugRepository;

  @Inject
  ParcoursService parcoursService;

  @Inject
  StatusService statusService;

  @Inject
  @RestClient
  StatusGateway statusGateway;

  @Inject
  Logger logger;

  private final SimulationsEngine engine = new SimulationsEngine();

  private volatile boolean abgeschaltet;
  private long letzteWarnungMillis;

  public boolean isAktiv() {
    return this.aktiv && !this.abgeschaltet;
  }

  /**
   * Hat sich die Simulation abgeschaltet, weil v5t11-status im Echtbetrieb läuft?
   */
  public boolean isAbgeschaltet() {
    return this.abgeschaltet;
  }

  @Scheduled(every = "${v5t11.fahrzeuge.simulation.intervall:100ms}", concurrentExecution = ConcurrentExecution.SKIP)
  synchronized void tick() {
    if (!isAktiv()) {
      return;
    }

    Set<String> belegt;
    try {
      belegt = berechne(System.currentTimeMillis());
    } catch (Exception e) {
      warneGedrosselt("Fehler bei der Simulationsberechnung: " + e, e);
      return;
    }

    abgleichen(belegt);
  }

  @Transactional
  Set<String> berechne(long jetzt) {
    return this.engine.tick(jetzt,
        this.statusService.isFahrbereit(),
        this.statusService.getFahrbetriebSeitMillis(),
        this.fahrzeugRepository.findOhneZugFahrzeugSortedByBetriebsnummer(),
        new Gleisweg(this.parcoursService::findNachbar),
        this.parcoursService::findGleisById,
        this.abvSekundenProEinheit);
  }

  /**
   * Belegte Gleise an v5t11-status melden.
   * <ul>
   * <li>Status 409: v5t11-status läuft im Echtbetrieb. Das ist dauerhaft, die Simulation schaltet sich ab.
   * <li>Andere Fehler, besonders Verbindungsprobleme, sind vorübergehend; es wird im nächsten Takt erneut versucht.
   * </ul>
   */
  void abgleichen(Set<String> belegt) {
    try {
      this.statusGateway.abgleichenGleisBesetzt(new ArrayList<>(belegt));
    } catch (WebApplicationException e) {
      if (e.getResponse().getStatus() == 409) {
        this.abgeschaltet = true;
        this.logger.error("v5t11-status läuft im Echtbetrieb: Die Fahrzeugsimulation wird abgeschaltet");
      } else {
        warneGedrosselt("Besetztabgleich mit v5t11-status fehlgeschlagen: " + e.getMessage(), null);
      }
    } catch (ProcessingException e) {
      warneGedrosselt("v5t11-status nicht erreichbar: " + e.getMessage(), null);
    }
  }

  private void warneGedrosselt(String meldung, Throwable ursache) {
    long jetzt = System.currentTimeMillis();
    if (jetzt - this.letzteWarnungMillis >= WARN_INTERVALL_MS) {
      this.letzteWarnungMillis = jetzt;
      if (ursache != null) {
        this.logger.warn(meldung, ursache);
      } else {
        this.logger.warn(meldung);
      }
    }
  }
}
