package de.gedoplan.v5t11.fahrzeuge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeug;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.fahrzeuge.messaging.OutgoingHandler;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EventDispatcherTest {

  private final List<FahrzeugPosition> gesendet = new ArrayList<>();
  private EventDispatcher dispatcher;

  @BeforeEach
  void init() {
    this.dispatcher = new EventDispatcher();
    this.dispatcher.outgoingHandler = new OutgoingHandler() {
      @Override
      public void publish(FahrzeugPosition position) {
        EventDispatcherTest.this.gesendet.add(position);
      }
    };
  }

  private static Fahrzeug fahrzeug(String betriebsnummer, Fahrzeug zug) {
    Fahrzeug fahrzeug = new Fahrzeug(betriebsnummer);
    // Rückreferenzen werden sonst von JPA gesetzt
    setField(fahrzeug.getPosition(), "fahrzeug", fahrzeug);
    if (zug != null) {
      setField(fahrzeug, "zugFahrzeug", zug);
    }
    return fahrzeug;
  }

  private static void setField(Object target, String name, Object value) {
    try {
      Field field = target.getClass().getDeclaredField(name);
      field.setAccessible(true);
      field.set(target, value);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }

  @Test
  void einzel_und_zugfahrzeuge_werden_gemeldet_gezogene_nicht() {
    Fahrzeug zug = fahrzeug("103 003", null);
    Fahrzeug gezogen = fahrzeug("PW-1", zug);

    this.dispatcher.dispatch(zug.getPosition());
    this.dispatcher.dispatch(gezogen.getPosition());

    assertEquals(1, this.gesendet.size());
    assertEquals("103 003", this.gesendet.get(0).getBetriebsnummer());
  }

  @Test
  void neu_gezogene_werden_ohne_gleis_gemeldet() {
    Fahrzeug gezogen = fahrzeug("PW-1", fahrzeug("103 003", null));
    gezogen.getPosition().setLastChangeMillis(1);

    this.dispatcher.meldeGezogene(List.of(gezogen));

    assertEquals(1, this.gesendet.size());
    FahrzeugPosition meldung = this.gesendet.get(0);
    assertEquals("PW-1", meldung.getBetriebsnummer());
    assertNull(meldung.getGleisId());
    assertTrue(meldung.getLastChangeMillis() > 1);
  }
}
