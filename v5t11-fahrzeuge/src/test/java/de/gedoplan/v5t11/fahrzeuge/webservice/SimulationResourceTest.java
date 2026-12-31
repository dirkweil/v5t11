package de.gedoplan.v5t11.fahrzeuge.webservice;

import de.gedoplan.v5t11.fahrzeuge.simulation.FahrzeugSimulationInfo;
import de.gedoplan.v5t11.fahrzeuge.simulation.SimulationsService;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SimulationResourceTest {

  boolean aktiv;
  RuntimeException fehler;
  final List<String> aufrufe = new ArrayList<>();
  SimulationResource resource;

  @BeforeEach
  void init() {
    this.aktiv = true;
    this.fehler = null;
    this.resource = new SimulationResource();
    this.resource.simulationsService = new SimulationsService() {
      @Override
      public boolean isAktiv() {
        return SimulationResourceTest.this.aktiv;
      }

      @Override
      public synchronized void setzePosition(String betriebsnummer, BereichselementId gleisId, int abstand, boolean zaehlrichtung) {
        SimulationResourceTest.this.aufrufe.add(betriebsnummer + "," + gleisId + "," + abstand + "," + zaehlrichtung);
        if (SimulationResourceTest.this.fehler != null) {
          throw SimulationResourceTest.this.fehler;
        }
      }

      @Override
      public synchronized List<FahrzeugSimulationInfo> getInfos() {
        return List.of(new FahrzeugSimulationInfo("V1", "G1@B", 100, true, 5, 500));
      }
    };
  }

  @Test
  void inaktiveSimulationAntwortetMit404() {
    this.aktiv = false;
    assertThrows(NotFoundException.class, () -> this.resource.getFahrzeuge());
    assertThrows(NotFoundException.class, () -> this.resource.setPosition("V1", "G1@B", 0, true));
    assertEquals(List.of(), this.aufrufe);
  }

  @Test
  void liefertDieZustaende() {
    assertEquals(1, this.resource.getFahrzeuge().size());
  }

  @Test
  void setPositionGibtDieParameterWeiter() {
    this.resource.setPosition("V1", "G1@B", 300, false);
    assertEquals(List.of("V1,G1@B,300,false"), this.aufrufe);
  }

  @Test
  void fehlendesGleisIst400() {
    assertThrows(BadRequestException.class, () -> this.resource.setPosition("V1", null, 0, true));
  }

  @Test
  void ungueltigesGleisformatIst400() {
    assertThrows(BadRequestException.class, () -> this.resource.setPosition("V1", "kaputt", 0, true));
  }

  @Test
  void ungueltigeWerteSind400() {
    this.fehler = new IllegalArgumentException("Abstand zu groß");
    assertThrows(BadRequestException.class, () -> this.resource.setPosition("V1", "G1@B", 99999, true));
  }

  @Test
  void unbekanntesFahrzeugIst404() {
    this.fehler = new NoSuchElementException("Unbekanntes Fahrzeug");
    assertThrows(NotFoundException.class, () -> this.resource.setPosition("V9", "G1@B", 0, true));
  }
}
