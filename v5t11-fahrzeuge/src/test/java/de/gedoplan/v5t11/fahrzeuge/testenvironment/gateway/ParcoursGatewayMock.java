package de.gedoplan.v5t11.fahrzeuge.testenvironment.gateway;

import de.gedoplan.v5t11.fahrzeuge.entity.baustein.Zentrale;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrstrasse.Fahrstrasse;
import de.gedoplan.v5t11.fahrzeuge.gateway.ParcoursGateway;
import de.gedoplan.v5t11.fahrzeuge.gateway.StatusGateway;
import de.gedoplan.v5t11.util.domain.attribute.DecoderAdr;
import de.gedoplan.v5t11.util.domain.attribute.FahrstrassenFilter;
import de.gedoplan.v5t11.util.domain.attribute.SystemTyp;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.annotation.Priority;
import jakarta.enterprise.context.Dependent;
import jakarta.enterprise.inject.Alternative;

import org.eclipse.microprofile.rest.client.inject.RestClient;

@Dependent
@RestClient
@Alternative
@Priority(1)
public class ParcoursGatewayMock implements ParcoursGateway {

  @Override
  public Set<Fahrstrasse> getFahrstrassen(FahrstrassenFilter filter) {
    return new HashSet<>();
  }
}
