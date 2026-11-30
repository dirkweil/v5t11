package de.gedoplan.v5t11.fahrzeuge.service;

import de.gedoplan.v5t11.fahrzeuge.entity.baustein.Zentrale;
import de.gedoplan.v5t11.fahrzeuge.gateway.StatusGateway;
import de.gedoplan.v5t11.util.cdi.Received;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.inject.Inject;
import lombok.Getter;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;

/**
 * Hält den Status der Zentrale (Gleisspannung, Kurzschluss).
 */
@ApplicationScoped
public class StatusService {

  @Inject
  @RestClient
  StatusGateway statusGateway;

  @Inject
  Logger logger;

  @Getter
  private final Zentrale zentrale = new Zentrale();

  /**
   * Zeitpunkt, seit dem Fahrbetrieb möglich ist (Millis seit 1970); 0, falls nicht.
   */
  @Getter
  private volatile long fahrbetriebSeitMillis;

  /**
   * Aktuellen Stand der Zentrale von v5t11-status holen.
   * Bei Fehlern wird angenommen: keine Gleisspannung, kein Kurzschluss.
   */
  public void loadZentrale() {
    Zentrale geladen;
    try {
      geladen = this.statusGateway.getZentrale();
    } catch (Exception e) {
      this.logger.warnf("Zentrale konnte nicht von v5t11-status gelesen werden (%s) - nehme Gleisspannung aus an", e.toString());
      geladen = null;
    }

    if (geladen == null) {
      geladen = new Zentrale();
    }
    uebernehmen(geladen);
  }

  void zentraleReceived(@ObservesAsync @Received Zentrale receivedObject) {
    uebernehmen(receivedObject);
    this.logger.debugf("Zentrale: %s", this.zentrale);
  }

  /**
   * Fahrbetrieb möglich?
   */
  public boolean isFahrbereit() {
    return this.zentrale.isGleisspannung() && !this.zentrale.isKurzschluss();
  }

  private synchronized void uebernehmen(Zentrale neu) {
    boolean vorherFahrbereit = isFahrbereit();
    this.zentrale.copyStatus(neu);
    boolean nachherFahrbereit = isFahrbereit();
    if (nachherFahrbereit && !vorherFahrbereit) {
      this.fahrbetriebSeitMillis = System.currentTimeMillis();
    } else if (!nachherFahrbereit) {
      this.fahrbetriebSeitMillis = 0;
    }
  }
}
