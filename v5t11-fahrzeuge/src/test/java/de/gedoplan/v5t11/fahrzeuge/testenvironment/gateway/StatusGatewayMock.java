package de.gedoplan.v5t11.fahrzeuge.testenvironment.gateway;

import de.gedoplan.v5t11.fahrzeuge.entity.baustein.Zentrale;
import de.gedoplan.v5t11.fahrzeuge.gateway.StatusGateway;
import de.gedoplan.v5t11.util.domain.attribute.DecoderAdr;
import de.gedoplan.v5t11.util.domain.attribute.SystemTyp;

import java.util.List;
import java.util.Map;

import jakarta.annotation.Priority;
import jakarta.enterprise.context.Dependent;
import jakarta.enterprise.inject.Alternative;

import org.eclipse.microprofile.rest.client.inject.RestClient;

@Dependent
@RestClient
@Alternative
@Priority(1)
public class StatusGatewayMock implements StatusGateway {

  @Override
  public void changeFahrzeugdecoder(DecoderAdr id, Boolean aktiv, Integer fahrstufe, Integer fktBits, Boolean licht, Boolean rueckwaerts) {
    throw new UnsupportedOperationException();
  }

  @Override
  public Map<Integer, Integer> getFahrzeugdecoderConfig(SystemTyp systemTyp, List<Integer> keys) {
    throw new UnsupportedOperationException();
  }

  @Override
  public void setFahrzeugdecoderConfig(SystemTyp systemTyp, Map<Integer, Integer> fahrzeugConfigParameters) {
    throw new UnsupportedOperationException();
  }

  @Override
  public void setLokcontrollerAssignment(String id, DecoderAdr lokId, int hornBits) {
    throw new UnsupportedOperationException();
  }

  @Override
  public int abgleichenGleisBesetzt(List<String> besetzteGleise) {
    throw new UnsupportedOperationException();
  }

  @Override
  public Zentrale getZentrale() {
    return new Zentrale();
  }

}
