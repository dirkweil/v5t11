package de.gedoplan.v5t11.status.webservice;

import de.gedoplan.v5t11.status.entity.Steuerung;
import de.gedoplan.v5t11.status.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.status.service.GleisBesetztAbgleich;

import java.util.List;
import java.util.Set;
import java.util.SortedSet;

import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("gleis")
@Dependent
public class GleisResource {

  @Inject
  Steuerung steuerung;

  @Inject
  GleisBesetztAbgleich gleisBesetztAbgleich;

  @GET
  @Path("{bereich}/{name}")
  @Produces(MediaType.TEXT_PLAIN + "; qs=1.0")
  public boolean getGleissBelegung(@PathParam("bereich") String bereich, @PathParam("name") String name) {

    return getGleis(bereich, name).isBesetzt();
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public SortedSet<Gleis> getGleise() {

    return this.steuerung.getGleise();
  }

  @GET
  @Path("{bereich}")
  @Produces(MediaType.APPLICATION_JSON)
  public Set<Gleis> getGleise(@PathParam("bereich") String bereich) {

    if (!this.steuerung.getBereiche().contains(bereich)) {
      throw new NotFoundException();
    }

    return this.steuerung.getGleise(bereich);
  }

  @GET
  @Path("{bereich}/{name}")
  @Produces(MediaType.APPLICATION_JSON + "; qs=0.7")
  public Gleis getGleis(@PathParam("bereich") String bereich, @PathParam("name") String name) {

    Gleis gleis = this.steuerung.getGleis(bereich, name);
    if (gleis == null) {
      throw new NotFoundException();
    }

    return gleis;
  }

  /**
   * Besetztzustand aller Gleise abgleichen (nur für die Simulation).
   * <p>
   * Die genannten Gleise werden auf besetzt, alle anderen auf frei gesetzt.
   * Nur möglich, wenn keine echte Zentrale angeschlossen ist.
   *
   * @param besetzteGleise Ids der besetzten Gleise (Format <code>name@bereich</code>)
   * @return Anzahl der geänderten Gleise; <code>409</code> im Echtbetrieb, <code>400</code> bei ungültigen Ids
   */
  @PUT
  @Path("besetzt-abgleich")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.TEXT_PLAIN)
  public Response abgleichen(List<String> besetzteGleise) {
    if (this.steuerung.getZentrale().isEchtbetrieb()) {
      return Response.status(Response.Status.CONFLICT)
        .entity("Besetztabgleich ist im Echtbetrieb nicht möglich")
        .build();
    }

    try {
      return Response.ok(Integer.toString(this.gleisBesetztAbgleich.abgleichen(besetzteGleise))).build();
    } catch (IllegalArgumentException e) {
      throw new BadRequestException(e.getMessage());
    }
  }
}
