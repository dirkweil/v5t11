package de.gedoplan.v5t11.leitstand.service;

import de.gedoplan.v5t11.leitstand.entity.Leitstand;
import de.gedoplan.v5t11.leitstand.entity.baustein.Zentrale;
import de.gedoplan.v5t11.leitstand.entity.fahrstrasse.Fahrstrasse;
import de.gedoplan.v5t11.leitstand.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.leitstand.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.leitstand.entity.fahrweg.Signal;
import de.gedoplan.v5t11.leitstand.entity.fahrweg.Weiche;
import de.gedoplan.v5t11.leitstand.persistence.FahrzeugPositionRepository;
import de.gedoplan.v5t11.leitstand.persistence.GleisRepository;
import de.gedoplan.v5t11.leitstand.persistence.SignalRepository;
import de.gedoplan.v5t11.leitstand.persistence.WeicheRepository;
import de.gedoplan.v5t11.util.cdi.Changed;
import de.gedoplan.v5t11.util.cdi.EventFirer;
import de.gedoplan.v5t11.util.cdi.Received;
import de.gedoplan.v5t11.util.domain.entity.Fahrwegelement;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.jboss.logging.Logger;

@ApplicationScoped
@Transactional(rollbackOn = Exception.class)
public class StatusUpdater {

  @Inject
  GleisRepository gleisRepository;

  @Inject
  SignalRepository signalRepository;

  @Inject
  WeicheRepository weicheRepository;

  @Inject
  FahrzeugPositionRepository fahrzeugPositionRepository;

  @Inject
  FahrstrassenManager fahrstrassenManager;

  @Inject
  Leitstand leitstand;

  @Inject
  Logger logger;

  @Inject
  EventFirer eventFirer;

  /**
   * Aktualisierung eines Gleiss.
   *
   * @param receivedObject Empfangenes Objekt mit dem neuen Status.
   */
  void gleisReceived(@Observes @Received Gleis receivedObject) {
    this.gleisRepository
      .findById(receivedObject.getId())
      .ifPresent(gleis -> copyStatus(gleis, receivedObject));
  }

  /**
   * Aktualisierung eines Signals.
   *
   * @param receivedObject Empfangenes Objekt mit dem neuen Status.
   */
  void signalReceived(@Observes @Received Signal receivedObject) {
    this.signalRepository
      .findById(receivedObject.getId())
      .ifPresent(signal -> copyStatus(signal, receivedObject));
  }

  /**
   * Aktualisierung einer Weiche.
   *
   * @param receivedObject Empfangenes Objekt mit dem neuen Status.
   */
  void weicheReceived(@Observes @Received Weiche receivedObject) {
    this.weicheRepository
      .findById(receivedObject.getId())
      .ifPresent(weiche -> copyStatus(weiche, receivedObject));
  }

  /**
   * Aktualisierung einer Fahrzeugposition. Ältere Meldungen als der bekannte Stand werden ignoriert; eine Position
   * ohne Gleis entfernt das Fahrzeug aus dem Bestand.
   *
   * @param receivedObject Empfangenes Objekt mit der neuen Position.
   */
  void fahrzeugPositionReceived(@Observes @Received FahrzeugPosition receivedObject) {
    this.logger.debugf("received %s", receivedObject);

    if (receivedObject.getBetriebsnummer() == null) {
      return;
    }

    FahrzeugPosition position = this.fahrzeugPositionRepository
      .findById(receivedObject.getBetriebsnummer())
      .orElse(null);

    if (position == null) {
      if (receivedObject.getGleisId() == null) {
        return;
      }
      this.fahrzeugPositionRepository.insert(receivedObject);
    } else if (position.getLastChangeMillis() > receivedObject.getLastChangeMillis()) {
      this.logger.debug("veraltet");
      return;
    } else if (receivedObject.getGleisId() == null) {
      this.fahrzeugPositionRepository.delete(position);
    } else if (!position.copyStatus(receivedObject)) {
      return;
    }

    this.eventFirer.fire(receivedObject, Changed.Literal.INSTANCE);
  }

  /**
   * Aktualisierung der Zentrale.
   *
   * @param receivedObject Empfangenes Objekt mit dem neuen Status.
   */
  void zentraleReceived(@ObservesAsync @Received Zentrale receivedObject) {
    Zentrale zentrale = this.leitstand.getZentrale();
    zentrale.copyStatus(receivedObject);
    this.eventFirer.fire(zentrale, Changed.Literal.INSTANCE);
  }

  private void copyStatus(Fahrwegelement to, Fahrwegelement from) {
    if (to != null && from.getLastChangeMillis() > to.getLastChangeMillis()) {
      if (to.copyStatus(from)) {
        if (this.logger.isDebugEnabled()) {
          this.logger.debug(to);
        }

        this.eventFirer.fire(to, Changed.Literal.INSTANCE);
      }
    }
  }

  /**
   * Aktualisierung einer Fahrstrasse.
   *
   * @param receivedObject Empfangenes Objekt mit dem neuen Status.
   */
  void FahrstrasseReceived(@ObservesAsync @Received Fahrstrasse receivedObject) {
    this.fahrstrassenManager.updateFahrstrasse(receivedObject);
  }

}