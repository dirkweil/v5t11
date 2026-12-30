package de.gedoplan.v5t11.status.service;

import de.gedoplan.v5t11.status.entity.Steuerung;
import de.gedoplan.v5t11.status.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.util.cdi.Changed;
import de.gedoplan.v5t11.util.cdi.EventFirer;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Abgleich des Besetztzustands aller Gleise mit einer vorgegebenen Menge (Simulation).
 * <p>
 * Alle genannten Gleise werden auf besetzt, alle anderen auf frei gesetzt.
 * Events werden nur für tatsächliche Änderungen gefeuert.
 */
@ApplicationScoped
public class GleisBesetztAbgleich {

  @Inject
  Steuerung steuerung;

  @Inject
  EventFirer eventFirer;

  /**
   * Besetztzustand abgleichen.
   *
   * @param besetzteGleise Ids der besetzten Gleise (Format <code>name@bereich</code>)
   * @return Anzahl der geänderten Gleise
   * @throws IllegalArgumentException wenn eine Id ungültig oder unbekannt ist; in diesem Fall wird nichts geändert
   */
  public int abgleichen(Collection<String> besetzteGleise) {
    Set<BereichselementId> besetztIds = new HashSet<>();
    for (String s : besetzteGleise) {
      BereichselementId id = BereichselementId.fromString(s);
      if (this.steuerung.getGleis(id.getBereich(), id.getName()) == null) {
        throw new IllegalArgumentException("Unbekanntes Gleis: " + s);
      }
      besetztIds.add(id);
    }

    int geaendert = 0;
    for (Gleis gleis : this.steuerung.getGleise()) {
      if (gleis.changeBesetzt(besetztIds.contains(gleis.getId()))) {
        this.eventFirer.fire(gleis, Changed.Literal.INSTANCE);
        geaendert++;
      }
    }
    return geaendert;
  }
}
