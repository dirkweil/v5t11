package de.gedoplan.v5t11.fahrzeuge.service;

import de.gedoplan.v5t11.fahrzeuge.entity.baustein.Zentrale;
import de.gedoplan.v5t11.fahrzeuge.testenvironment.gateway.StatusGatewayMock;
import org.jboss.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatusServiceTest {

  private StatusService service;

  @BeforeEach
  void init() {
    this.service = new StatusService();
    this.service.logger = Logger.getLogger(StatusServiceTest.class);
  }

  private static Zentrale zentrale(boolean gleisspannung, boolean kurzschluss) {
    Zentrale z = new Zentrale();
    z.setGleisspannung(gleisspannung);
    z.setKurzschluss(kurzschluss);
    return z;
  }

  @Test
  void loadZentrale() {
    this.service.statusGateway = new StatusGatewayMock() {
      @Override
      public Zentrale getZentrale() {
        return zentrale(true, false);
      }
    };
    this.service.loadZentrale();
    assertTrue(this.service.isFahrbereit());
    assertTrue(this.service.getFahrbetriebSeitMillis() > 0);
  }

  @Test
  void loadZentraleFehler() {
    this.service.statusGateway = new StatusGatewayMock() {
      @Override
      public Zentrale getZentrale() {
        throw new RuntimeException("status nicht erreichbar");
      }
    };
    this.service.zentraleReceived(zentrale(true, false));
    this.service.loadZentrale();
    assertFalse(this.service.getZentrale().isGleisspannung());
    assertFalse(this.service.getZentrale().isKurzschluss());
    assertFalse(this.service.isFahrbereit());
    assertEquals(0, this.service.getFahrbetriebSeitMillis());
  }

  @Test
  void received() throws Exception {
    this.service.zentraleReceived(zentrale(true, false));
    long seit = this.service.getFahrbetriebSeitMillis();
    assertTrue(this.service.isFahrbereit());

    // Weitere Meldung ohne Wechsel ändert den Zeitpunkt nicht
    Thread.sleep(5);
    this.service.zentraleReceived(zentrale(true, false));
    assertEquals(seit, this.service.getFahrbetriebSeitMillis());

    this.service.zentraleReceived(zentrale(true, true));
    assertFalse(this.service.isFahrbereit());
    assertEquals(0, this.service.getFahrbetriebSeitMillis());

    this.service.zentraleReceived(zentrale(false, false));
    assertFalse(this.service.isFahrbereit());
  }
}
