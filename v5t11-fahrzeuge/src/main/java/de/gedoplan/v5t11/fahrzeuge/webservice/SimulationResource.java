package de.gedoplan.v5t11.fahrzeuge.webservice;

import de.gedoplan.v5t11.fahrzeuge.simulation.FahrzeugSimulationInfo;
import de.gedoplan.v5t11.fahrzeuge.simulation.SimulationsService;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;

import java.util.List;
import java.util.NoSuchElementException;

import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

/**
 * Zugriff auf die Fahrzeugsimulation.
 * <p>
 * Alle Aufrufe antworten mit {@code 404}, solange die Simulation nicht eingeschaltet ist
 * ({@code v5t11.fahrzeuge.simulation.aktiv=true}) oder sich abgeschaltet hat.
 */
@Path("simulation/fahrzeug")
@Dependent
public class SimulationResource {

  @Inject
  SimulationsService simulationsService;

  /**
   * "Wahre" Zustände der simulierten Fahrzeuge liefern, z. B. zum Vergleich mit der Positionsverfolgung.
   */
  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public List<FahrzeugSimulationInfo> getFahrzeuge() {
    pruefeAktiv();
    return this.simulationsService.getInfos();
  }

  /**
   * Fahrzeug auf ein Gleis setzen. Es steht danach dort.
   *
   * @param betriebsnummer Betriebsnummer des Einzel- bzw. Zugfahrzeugs
   * @param gleis Gleis im Format {@code name@bereich}
   * @param abstand Abstand der Fahrzeugmitte vom Gleisanfang in mm
   * @param zaehlrichtung Fährt das Fahrzeug vorwärts in Zählrichtung?
   */
  @PUT
  @Path("{betriebsnummer}/position")
  @Consumes(MediaType.MEDIA_TYPE_WILDCARD)
  public void setPosition(
      @PathParam("betriebsnummer") String betriebsnummer,
      @QueryParam("gleis") String gleis,
      @QueryParam("abstand") @DefaultValue("0") int abstand,
      @QueryParam("zaehlrichtung") @DefaultValue("true") boolean zaehlrichtung) {
    pruefeAktiv();

    if (gleis == null) {
      throw new BadRequestException("Parameter gleis fehlt");
    }

    try {
      this.simulationsService.setzePosition(betriebsnummer, BereichselementId.fromString(gleis), abstand, zaehlrichtung);
    } catch (NoSuchElementException e) {
      throw new NotFoundException(e.getMessage());
    } catch (IllegalArgumentException e) {
      throw new BadRequestException(e.getMessage());
    }
  }

  private void pruefeAktiv() {
    if (!this.simulationsService.isAktiv()) {
      throw new NotFoundException("Simulation nicht aktiv");
    }
  }
}
