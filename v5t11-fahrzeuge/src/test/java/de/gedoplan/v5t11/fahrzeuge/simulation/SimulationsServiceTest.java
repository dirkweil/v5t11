package de.gedoplan.v5t11.fahrzeuge.simulation;

import de.gedoplan.v5t11.fahrzeuge.gateway.StatusGateway;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Set;

import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;

import org.jboss.logging.Logger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
}
