package de.gedoplan.v5t11.fahrzeuge.simulation;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeug;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.fahrzeuge.gateway.StatusGateway;
import de.gedoplan.v5t11.fahrzeuge.persistence.FahrzeugRepository;
import de.gedoplan.v5t11.fahrzeuge.service.FahrzeugPositionService;
import de.gedoplan.v5t11.fahrzeuge.service.ParcoursService;
import de.gedoplan.v5t11.util.cdi.EventFirer;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;

import org.jboss.logging.Logger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulationsServiceTest {

  private static SimulationsService service(RuntimeException fehler, List<List<String>> aufrufe) {
    SimulationsService service = new SimulationsService();
    service.logger = Logger.getLogger(SimulationsServiceTest.class);
    service.aktiv = true;
    service.statusGateway = (StatusGateway) Proxy.newProxyInstance(StatusGateway.class.getClassLoader(),
        new Class<?>[] { StatusGateway.class }, (proxy, method, args) -> {
          if (method.getName().equals("abgleichenGleisBesetzt")) {
            @SuppressWarnings("unchecked")
            List<String> ids = (List<String>) args[0];
            aufrufe.add(ids);
            if (fehler != null) {
              throw fehler;
            }
            return 0;
          }
          throw new UnsupportedOperationException(method.getName());
        });
    return service;
  }

  @Test
  void erfolgreicherAbgleichSendetDieBelegtenGleise() {
    List<List<String>> aufrufe = new java.util.ArrayList<>();
    SimulationsService service = service(null, aufrufe);
    service.abgleichen(Set.of("G1@B"));
    assertEquals(List.of(List.of("G1@B")), aufrufe);
    assertTrue(service.isAktiv());
  }

  @Test
  void conflictSchaltetDieSimulationDauerhaftAb() {
    SimulationsService service = service(new WebApplicationException(409), new java.util.ArrayList<>());
    service.abgleichen(Set.of());
    assertTrue(service.isAbgeschaltet());
    assertFalse(service.isAktiv());
  }

  @Test
  void verbindungsfehlerSindVorUebergehend() {
    SimulationsService service = service(new ProcessingException("connection refused"), new java.util.ArrayList<>());
    service.abgleichen(Set.of());
    assertFalse(service.isAbgeschaltet());
    assertTrue(service.isAktiv());
  }

  @Test
  void andereHttpFehlerSchaltenNichtAb() {
    SimulationsService service = service(new WebApplicationException(400), new java.util.ArrayList<>());
    service.abgleichen(Set.of());
    assertFalse(service.isAbgeschaltet());
  }

  // ---------- Fahrzeug auf Gleis setzen ----------

  private Gleis g1 = GleiswegTest.gleis("G1@B", 1000);
  private Fahrzeug fahrzeug = new Fahrzeug("V1");
  private final List<Object> events = new ArrayList<>();
  private final List<String> gezogeneAktualisiert = new ArrayList<>();

  private SimulationsService positionsService() {
    SimulationsService service = new SimulationsService();
    service.logger = Logger.getLogger(SimulationsServiceTest.class);
    service.parcoursService = new ParcoursService() {
      @Override
      public Optional<Gleis> findGleisById(BereichselementId id) {
        return Optional.ofNullable(Map.of(SimulationsServiceTest.this.g1.getId(), SimulationsServiceTest.this.g1).get(id));
      }
    };
    service.fahrzeugRepository = new FahrzeugRepository() {
      @Override
      public Optional<Fahrzeug> findById(String id) {
        return "V1".equals(id) ? Optional.of(SimulationsServiceTest.this.fahrzeug) : Optional.empty();
      }
    };
    service.fahrzeugPositionService = new FahrzeugPositionService() {
      @Override
      public synchronized void aktualisiereGezogene(String betriebsnummer) {
        SimulationsServiceTest.this.gezogeneAktualisiert.add(betriebsnummer);
      }
    };
    service.eventFirer = new EventFirer() {
      @Override
      public void fire(Object event, Annotation... qualifiers) {
        SimulationsServiceTest.this.events.add(event);
      }
    };
    return service;
  }

  @Test
  void setzePositionSetztSimulationUndPositionsverfolgung() {
    SimulationsService service = positionsService();
    FahrzeugPosition position = this.fahrzeug.getPosition();
    position.setIstFahrstufe(5);

    service.setzePosition("V1", this.g1.getId(), 300, false);

    assertEquals(this.g1.getId(), position.getGleisId());
    assertEquals(300, position.getAbstand());
    assertFalse(position.isZaehlrichtung());
    assertEquals(0.0, position.getIstFahrstufe());
    assertEquals(List.of(position), this.events);
    assertEquals(List.of("V1"), this.gezogeneAktualisiert);

    var infos = service.getInfos();
    assertEquals(1, infos.size());
    assertEquals("V1", infos.get(0).betriebsnummer());
    assertEquals("G1@B", infos.get(0).gleis());
    assertEquals(300, infos.get(0).abstand());
    assertFalse(infos.get(0).zaehlrichtung());
    assertEquals(0, infos.get(0).geschwindigkeit());
  }

  @Test
  void setzePositionAufUnbekanntesGleisAendertNichts() {
    SimulationsService service = positionsService();
    assertThrows(IllegalArgumentException.class,
      () -> service.setzePosition("V1", BereichselementId.fromString("X@B"), 0, true));
    assertTrue(service.getInfos().isEmpty());
    assertTrue(this.events.isEmpty());
  }

  @Test
  void setzePositionAusserhalbDesGleisesWirdAbgelehnt() {
    SimulationsService service = positionsService();
    assertThrows(IllegalArgumentException.class, () -> service.setzePosition("V1", this.g1.getId(), 1001, true));
    assertThrows(IllegalArgumentException.class, () -> service.setzePosition("V1", this.g1.getId(), -1, true));
    assertTrue(service.getInfos().isEmpty());
  }

  @Test
  void setzePositionUnbekanntesFahrzeug() {
    SimulationsService service = positionsService();
    assertThrows(NoSuchElementException.class, () -> service.setzePosition("V9", this.g1.getId(), 100, true));
    assertTrue(service.getInfos().isEmpty());
  }

  @Test
  void setzePositionGezogenesFahrzeugWirdAbgelehnt() throws Exception {
    Fahrzeug zug = new Fahrzeug("Z");
    Field feld = Fahrzeug.class.getDeclaredField("zugFahrzeug");
    feld.setAccessible(true);
    feld.set(this.fahrzeug, zug);

    SimulationsService service = positionsService();
    assertThrows(IllegalArgumentException.class, () -> service.setzePosition("V1", this.g1.getId(), 100, true));
    assertTrue(service.getInfos().isEmpty());
    assertTrue(this.events.isEmpty());
  }
}
